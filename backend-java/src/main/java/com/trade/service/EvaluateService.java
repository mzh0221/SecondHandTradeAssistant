package com.trade.service;

import com.trade.dto.Evaluation;
import com.trade.mapper.BargainSessionMapper;
import com.trade.mapper.ItemMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 价格评估服务：基于同类别商品的价格统计给出参考区间与定价建议。
 * <p>
 * 数据源（课题进阶①要求对比"同类商品历史成交价"）：
 * 样本按优先级选取——
 * 1. 同类别同成色历史成交价（ACCEPTED 会话最终成交价，样本 ≥ MIN_SAMPLE）；
 * 2. 同类别历史成交价（样本 ≥ MIN_SAMPLE）；
 * 3. 同类别同成色在售标价（样本 ≥ MIN_SAMPLE）；
 * 4. 同类别在售标价（兜底，非空即用）。
 * 来源通过 evaluation.basis 标识（DEAL_PRICE / ON_SALE_PRICE / EMPTY），
 * 参考区间 = [均值 - 标准差, 均值 + 标准差]；
 * 建议：价格低于区间下限 -> LOW偏低；高于区间上限 -> HIGH偏高；否则 REASONABLE 合理。
 */
@Service
public class EvaluateService {

    /** 建议枚举文本 */
    private static final String LOW = "LOW";
    private static final String REASONABLE = "REASONABLE";
    private static final String HIGH = "HIGH";

    /** 数据来源枚举 */
    private static final String BASIS_DEAL = "DEAL_PRICE";
    private static final String BASIS_ON_SALE = "ON_SALE_PRICE";
    private static final String BASIS_EMPTY = "EMPTY";

    /** 成色/类别分组样本最小量：低于该量级的统计离散度过大，放宽到更大样本池 */
    private static final int MIN_SAMPLE = 3;

    private final ItemMapper itemMapper;
    private final BargainSessionMapper bargainSessionMapper;

    public EvaluateService(ItemMapper itemMapper, BargainSessionMapper bargainSessionMapper) {
        this.itemMapper = itemMapper;
        this.bargainSessionMapper = bargainSessionMapper;
    }

    /**
     * 评估某商品在其同类别（优先同成色）中的价格定位。
     *
     * @param category  商品类别
     * @param condition 商品成色（可空，用于细分样本）
     * @param price     商品价格
     * @return 评估结果（含均值/标准差/参考区间/建议/数据来源）
     */
    public Evaluation evaluate(String category, String condition, BigDecimal price) {
        // null 防护：价格或类别缺失时直接给出空评估，避免后续 NPE
        if (category == null || price == null) {
            return emptyEvaluation("参数缺失，无法评估");
        }

        // 按优先级收集样本（成交价优先，其次在售价；成色细分不足则放宽到全类别）
        SampleResult sample = collectSamples(category, condition);
        List<BigDecimal> valid = sample.prices;
        Evaluation eval = new Evaluation();
        eval.setBasis(sample.basis);
        eval.setBasisText(sample.basisText);
        eval.setSameCategoryCount(valid.size());

        if (valid.isEmpty()) {
            eval.setAdvice(REASONABLE);
            eval.setAdviceText("暂无同类商品数据，无法评估");
            return eval;
        }

        // 单遍遍历同时累计 sum / sumSq，避免两次流式扫描
        double sum = 0.0, sumSq = 0.0;
        for (BigDecimal p : valid) {
            double d = p.doubleValue();
            sum += d;
            sumSq += d * d;
        }
        double mean = sum / valid.size();
        // 总体方差 = E[x^2] - E[x]^2（钳制非负，避免浮点误差导致负值）
        double variance = Math.max(0, sumSq / valid.size() - mean * mean);
        double std = Math.sqrt(variance);

        BigDecimal meanBd = round(mean);
        BigDecimal stdBd = round(std);
        // 区间下界不为负：价格不可能低于 0 元
        BigDecimal low = round(Math.max(0, mean - std));
        BigDecimal high = round(mean + std);

        eval.setMeanPrice(meanBd);
        eval.setStdDev(stdBd);
        eval.setReferenceRange(List.of(low, high));

        // 定价判断
        double p = price.doubleValue();
        if (p < mean - std) {
            eval.setAdvice(LOW);
            eval.setAdviceText("定价低于同类均价，很划算");
        } else if (p > mean + std) {
            eval.setAdvice(HIGH);
            eval.setAdviceText("定价高于同类均价，略贵");
        } else {
            eval.setAdvice(REASONABLE);
            eval.setAdviceText("定价与同类均价相当，合理");
        }
        return eval;
    }

    /**
     * 按优先级收集价格样本：
     * 成交价（DEAL_PRICE）> 在售标价（ON_SALE_PRICE）；成色细分样本不足 MIN_SAMPLE 时放宽到全类别。
     */
    private SampleResult collectSamples(String category, String condition) {
        boolean hasCondition = condition != null && !condition.isBlank();
        // 1. 同类别同成色历史成交价
        if (hasCondition) {
            List<BigDecimal> byConditionDeal = bargainSessionMapper.findDealPricesByCategory(category, condition);
            if (byConditionDeal.size() >= MIN_SAMPLE) {
                return new SampleResult(byConditionDeal, BASIS_DEAL, "基于同类" + condition + "商品的历史成交价");
            }
        }
        // 2. 同类别历史成交价
        List<BigDecimal> deal = bargainSessionMapper.findDealPricesByCategory(category, null);
        if (deal.size() >= MIN_SAMPLE) {
            return new SampleResult(deal, BASIS_DEAL, "基于同类商品的历史成交价");
        }
        // 3. 同类别同成色在售标价
        if (hasCondition) {
            List<BigDecimal> byConditionOnSale = itemMapper.findPricesByCategoryOnSale(category, condition);
            if (byConditionOnSale.size() >= MIN_SAMPLE) {
                return new SampleResult(byConditionOnSale, BASIS_ON_SALE, "基于同类" + condition + "在售商品标价");
            }
        }
        // 4. 同类别在售标价（兜底）
        List<BigDecimal> onSale = itemMapper.findPricesByCategoryOnSale(category, null);
        if (!onSale.isEmpty()) {
            return new SampleResult(onSale, BASIS_ON_SALE, "基于同类在售商品标价");
        }
        return new SampleResult(new ArrayList<>(), BASIS_EMPTY, "暂无同类商品数据，无法评估");
    }

    /** 空评估（无数据时返回，前端可隐藏评估模块） */
    private Evaluation emptyEvaluation(String text) {
        Evaluation eval = new Evaluation();
        eval.setSameCategoryCount(0);
        eval.setAdvice(REASONABLE);
        eval.setAdviceText(text);
        eval.setBasis(BASIS_EMPTY);
        eval.setBasisText("暂无数据，无法评估");
        return eval;
    }

    /** 保留两位小数 */
    private BigDecimal round(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }

    /** 采样结果：价格列表 + 来源标识 + 来源文案 */
    private static final class SampleResult {
        final List<BigDecimal> prices;
        final String basis;
        final String basisText;

        SampleResult(List<BigDecimal> prices, String basis, String basisText) {
            this.prices = prices.stream().filter(Objects::nonNull).toList();
            this.basis = basis;
            this.basisText = basisText;
        }
    }
}

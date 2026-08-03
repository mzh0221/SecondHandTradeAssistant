package com.trade.service;

import com.trade.dto.Evaluation;
import com.trade.dto.ExtractResult;
import com.trade.dto.ItemCreateRequest;
import com.trade.dto.ItemDetail;
import com.trade.entity.Item;
import com.trade.mapper.ItemMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * 商品服务：发布（自动提取）、详情（含价格评估）。
 */
@Service
public class ItemService {

    private final ItemMapper itemMapper;
    private final ExtractService extractService;
    private final EvaluateService evaluateService;

    public ItemService(ItemMapper itemMapper, ExtractService extractService,
                       EvaluateService evaluateService) {
        this.itemMapper = itemMapper;
        this.extractService = extractService;
        this.evaluateService = evaluateService;
    }

    /**
     * 商品详情（含价格评估，评估样本优先历史成交价、优先同成色）。
     */
    public ItemDetail getDetail(Long id) {
        Item item = itemMapper.findById(id);
        if (item == null) {
            throw new IllegalArgumentException("商品不存在: id=" + id);
        }
        Evaluation evaluation = evaluateService.evaluate(
                item.getCategory(), item.getItemCondition(), item.getPrice());
        ItemDetail detail = new ItemDetail();
        detail.setItem(item);
        detail.setEvaluation(evaluation);
        return detail;
    }

    /**
     * 发布商品：description 非空时先用 ExtractService 自动提取
     * category/price/itemCondition；body 中显式字段优先于提取结果。
     * <p>
     * 卖家身份（sellerId/seller）由登录 Token 决定，不信任请求体，防止冒充他人发布；
     * 类别/成色/价格最终缺失时抛业务异常（400），避免落库脏数据。
     *
     * @param req        发布请求
     * @param sellerId   当前登录用户 ID（来自 Token）
     * @param sellerName 当前登录用户昵称（覆盖请求体中的 seller 字段）
     */
    public Item create(ItemCreateRequest req, Long sellerId, String sellerName) {
        if (req.getName() == null || req.getName().isBlank()) {
            throw new IllegalArgumentException("商品名(name)不能为空");
        }
        if (sellerId == null || sellerName == null || sellerName.isBlank()) {
            throw new IllegalArgumentException("请先登录后再发布商品");
        }
        // 1. 自动提取（描述非空才提取）
        boolean hasDescription = req.getDescription() != null && !req.getDescription().isBlank();
        ExtractResult extracted = hasDescription ? extractService.extract(req.getDescription()) : null;

        // 2. 组装商品：显式字段优先，缺省用提取结果
        Item item = new Item();
        item.setName(req.getName().trim());
        item.setDescription(req.getDescription());
        item.setSeller(sellerName.trim());
        item.setSellerId(sellerId);
        item.setStatus("ON_SALE");

        if (req.getCategory() != null && !req.getCategory().isBlank()) {
            item.setCategory(req.getCategory().trim());
        } else if (extracted != null) {
            item.setCategory(extracted.getCategory());
        }

        if (req.getItemCondition() != null && !req.getItemCondition().isBlank()) {
            item.setItemCondition(req.getItemCondition().trim());
        } else if (extracted != null) {
            item.setItemCondition(extracted.getItemCondition());
        }

        if (req.getPrice() != null) {
            item.setPrice(req.getPrice());
        } else if (extracted != null) {
            item.setPrice(extracted.getPrice());
        }

        // 3. 必填字段兜底校验（category/item_condition/price 为 NOT NULL）
        if (item.getCategory() == null || item.getCategory().isBlank()) {
            throw new IllegalArgumentException("无法识别商品类别，请手动选择");
        }
        if (item.getItemCondition() == null || item.getItemCondition().isBlank()) {
            throw new IllegalArgumentException("无法识别商品成色，请手动选择");
        }
        if (item.getPrice() == null || item.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("无法识别商品价格，请手动填写");
        }

        // 4. 入库并回查完整对象（含 id / createdAt）
        itemMapper.insert(item);
        return itemMapper.findById(item.getId());
    }

    /**
     * 智能提取：发布页"智能提取"按钮调用。
     */
    public ExtractResult extractText(String text) {
        return extractService.extract(text);
    }
}

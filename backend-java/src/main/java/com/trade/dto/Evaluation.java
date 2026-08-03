package com.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 价格评估结果：基于同类（同类别在售）商品均价/标准差给出参考区间与建议。
 */
@Data
public class Evaluation {

    /** 同类商品均价 */
    private BigDecimal meanPrice;

    /** 同类商品价格标准差 */
    private BigDecimal stdDev;

    /** 参考区间 [下限, 上限]，即 均值±标准差 */
    private List<BigDecimal> referenceRange;

    /** 建议：LOW偏低 / REASONABLE合理 / HIGH偏高 */
    private String advice;

    /** 建议文案 */
    private String adviceText;

    /** 参与统计的同类商品数量 */
    private long sameCategoryCount;

    /** 统计数据来源：DEAL_PRICE=基于历史成交价 / ON_SALE_PRICE=基于在售标价 / EMPTY=无数据 */
    private String basis;

    /** 数据来源说明（展示给用户，如"基于同类八成新商品的历史成交价"） */
    private String basisText;
}

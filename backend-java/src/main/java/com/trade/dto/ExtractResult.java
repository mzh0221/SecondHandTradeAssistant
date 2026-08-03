package com.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 智能提取结果：从自由文本中提取 类别/价格/成色/关键词。
 */
@Data
public class ExtractResult {

    /** 提取出的类别（五类之一） */
    private String category;

    /** 提取出的价格（元） */
    private BigDecimal price;

    /** 提取出的成色 */
    private String itemCondition;

    /** 提取出的商品关键词（如"安卓平板"） */
    private List<String> keywords;
}

package com.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 发布商品请求体。
 * name 必填；category/itemCondition/price 可选——
 * 缺省时由 ExtractService 从 description 自动提取，显式字段优先；
 * 最终仍缺失的必填字段（类别/成色/价格）由后端兜底校验并返回 400。
 * <p>
 * 注意：seller 字段仅为前端兼容保留，实际卖家身份以登录 Token 为准（后端覆盖），防止冒充他人发布。
 */
@Data
public class ItemCreateRequest {

    /** 商品名（必填） */
    private String name;

    /** 详细描述 */
    private String description;

    /** 类别（可选，显式优先于提取结果） */
    private String category;

    /** 成色（可选，显式优先于提取结果） */
    private String itemCondition;

    /** 价格（可选，显式优先于提取结果） */
    private BigDecimal price;

    /** 卖家昵称（前端兼容保留，后端忽略，以登录 Token 用户为准） */
    private String seller;
}

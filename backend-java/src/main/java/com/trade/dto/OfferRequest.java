package com.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 出价/还价请求体：{ price, content }
 * 买家出价（offer）与卖家还价（counter）复用同一结构。
 */
@Data
public class OfferRequest {

    /** 报价金额 */
    private BigDecimal price;

    /** 话术内容 */
    private String content;
}

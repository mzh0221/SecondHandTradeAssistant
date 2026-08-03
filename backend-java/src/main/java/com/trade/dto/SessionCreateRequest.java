package com.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 发起议价请求体：{ itemId, buyerId, offerPrice }
 */
@Data
public class SessionCreateRequest {

    /** 商品ID */
    private Long itemId;

    /** 买家ID（users.id） */
    private Long buyerId;

    /** 买家首次出价 */
    private BigDecimal offerPrice;
}

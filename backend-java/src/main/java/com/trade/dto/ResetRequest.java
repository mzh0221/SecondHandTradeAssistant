package com.trade.dto;

import lombok.Data;

/**
 * 重新议价请求体：{ itemId }
 * 用于 REJECTED 后“重新议价”，删除该商品上的旧会话。
 */
@Data
public class ResetRequest {

    /** 商品ID */
    private Long itemId;
}

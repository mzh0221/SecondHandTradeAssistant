package com.trade.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 议价会话实体，对应表 bargain_session。
 * 状态机核心表：NEGOTIATING议价中 / ACCEPTED成交 / REJECTED结束。
 */
@Data
public class BargainSession {

    /** 会话ID */
    private Long id;

    /** 商品ID */
    private Long itemId;

    /** 买家ID（users.id） */
    private Long buyerId;

    /** 卖家名（冗余自 item.seller） */
    private String sellerName;

    /** 商品名（冗余，便于会话列表展示） */
    private String itemName;

    /** 当前协商价 */
    private BigDecimal currentPrice;

    /** 状态：NEGOTIATING / ACCEPTED / REJECTED */
    private String status;

    /** 创建时间 */
    private LocalDateTime createdAt;

    /** 更新时间 */
    private LocalDateTime updatedAt;
}

package com.trade.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内信会话摘要（消息页左侧会话列表项）。
 */
@Data
public class Conversation {

    /** 对方用户ID */
    private Long otherId;

    /** 对方昵称 */
    private String otherName;

    /** 最后一条消息内容 */
    private String lastContent;

    /** 最后一条消息时间 */
    private LocalDateTime lastTime;

    /** 未读数 */
    private long unread;

    /** 关联商品ID（会话中最近一条带 itemId 的消息所关联，可为空） */
    private Long itemId;

    /** 关联商品名 */
    private String itemName;

    /** 关联商品标价 */
    private java.math.BigDecimal itemPrice;

    /** 关联商品状态：ON_SALE / SOLD（前端据此决定是否展示议价面板） */
    private String itemStatus;
}

package com.trade.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 议价消息实体，对应表 bargain_message。
 * 每次出价/还价/接受/拒绝都落一条消息，用于前端聊天窗。
 * sender：BUYER（买家）/ SELLER（卖家）
 * role：OFFER出价 / COUNTER还价 / ACCEPT接受 / REJECT拒绝
 */
@Data
public class BargainMessage {

    /** 消息ID */
    private Long id;

    /** 议价会话ID */
    private Long sessionId;

    /** 发送方：BUYER / SELLER */
    private String sender;

    /** 消息角色：OFFER / COUNTER / ACCEPT / REJECT */
    private String role;

    /** 本次报价（接受/拒绝可为空） */
    private BigDecimal price;

    /** 话术内容 */
    private String content;

    /** 发送时间 */
    private LocalDateTime createdAt;
}

package com.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 消息页合并聊天流中的单条消息（私信 + 议价消息统一格式）。
 * <p>
 * type：
 * - CHAT    站内信私信，sender 为 ME（我发的）/ OTHER（对方发的）
 * - BARGAIN 议价消息，sender 为 BUYER / SELLER，role 为 OFFER/COUNTER/ACCEPT/REJECT
 */
@Data
public class ChatMessage {

    /** 消息ID */
    private Long id;

    /** 消息类型：CHAT / BARGAIN */
    private String type;

    /** 发送方：ME / OTHER（CHAT），BUYER / SELLER（BARGAIN） */
    private String sender;

    /** 议价角色：OFFER / COUNTER / ACCEPT / REJECT（仅 BARGAIN） */
    private String role;

    /** 本次报价（仅议价出价/还价有值） */
    private BigDecimal price;

    /** 内容 */
    private String content;

    /** 时间 */
    private LocalDateTime createdAt;
}

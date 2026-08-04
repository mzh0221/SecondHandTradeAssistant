package com.trade.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 站内信（用户间私信）。
 */
@Data
public class Message {

    private Long id;

    /** 发送方（users.id） */
    private Long senderId;

    /** 接收方（users.id） */
    private Long receiverId;

    /** 消息内容 */
    private String content;

    /** 关联商品（可空，来自详情页“联系卖家”） */
    private Long itemId;

    /** 是否已读：0未读/1已读（字段名与数据库列 is_read 的驼峰映射一致） */
    private Boolean isRead;

    private LocalDateTime createdAt;
}

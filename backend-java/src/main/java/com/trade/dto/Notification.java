package com.trade.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 推送消息（红点）：{ id, itemId, content, read, createdAt }
 * 注意：schema 中无独立通知表，由 PushService 依据收藏/浏览兴趣实时生成，
 * 已读状态由后端内存维护（Demo 简化方案）。
 */
@Data
public class Notification {

    /** 通知ID（此处以商品ID充当，保证稳定） */
    private Long id;

    /** 关联商品ID */
    private Long itemId;

    /** 通知内容，如"您关注的[数码电子]有新品上架：..." */
    private String content;

    /** 是否已读 */
    private boolean read;

    /** 生成时间（取商品发布时间） */
    private LocalDateTime createdAt;
}

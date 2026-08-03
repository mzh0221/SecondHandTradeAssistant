package com.trade.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户行为日志实体，对应表 user_log。
 * 记录收藏/浏览行为，作为"长期记忆"驱动同类商品新上架主动推送。
 * actionType：FAVORITE收藏 / BROWSE浏览
 */
@Data
public class UserLog {

    /** 日志ID */
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 商品ID */
    private Long itemId;

    /** 行为类型：FAVORITE / BROWSE */
    private String actionType;

    /** 行为时间 */
    private LocalDateTime createdAt;
}

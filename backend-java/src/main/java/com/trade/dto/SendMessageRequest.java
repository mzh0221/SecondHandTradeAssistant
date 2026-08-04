package com.trade.dto;

import lombok.Data;

/**
 * 发送站内信请求体。
 */
@Data
public class SendMessageRequest {

    /** 接收方用户ID（必填） */
    private Long receiverId;

    /** 消息内容（必填） */
    private String content;

    /** 关联商品（可空，来自详情页“联系卖家”） */
    private Long itemId;
}

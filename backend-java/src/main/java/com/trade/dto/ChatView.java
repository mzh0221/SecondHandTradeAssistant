package com.trade.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 消息页聊天视图：合并私信 + 议价消息的统一聊天流，及议价面板状态。
 * 对应接口契约：GET /api/messages/with/{userId}?itemId={itemId}
 */
@Data
public class ChatView {

    /** 合并后的聊天消息（按时间升序） */
    private List<ChatMessage> messages;

    /** 议价状态摘要（会话关联商品时返回，可空） */
    private BargainBrief bargain;

    /** 关联商品ID（itemId 参数非空时返回） */
    private Long itemId;

    /** 关联商品名 */
    private String itemName;

    /** 关联商品标价 */
    private BigDecimal itemPrice;

    /** 关联商品状态：ON_SALE / SOLD */
    private String itemStatus;
}

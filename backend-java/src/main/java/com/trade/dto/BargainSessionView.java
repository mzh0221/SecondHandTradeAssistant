package com.trade.dto;

import com.trade.entity.BargainMessage;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 议价会话视图：会话信息 + 消息列表。
 * 对应接口契约：{ sessionId, itemId, buyerId, sellerName, itemName, currentPrice, status, messages }
 */
@Data
public class BargainSessionView {

    /** 会话ID */
    private Long sessionId;

    /** 商品ID */
    private Long itemId;

    /** 买家ID */
    private Long buyerId;

    /** 卖家名 */
    private String sellerName;

    /** 商品名 */
    private String itemName;

    /** 当前协商价 */
    private BigDecimal currentPrice;

    /** 状态：NEGOTIATING / ACCEPTED / REJECTED */
    private String status;

    /** 消息列表（聊天窗） */
    private List<BargainMessage> messages;
}

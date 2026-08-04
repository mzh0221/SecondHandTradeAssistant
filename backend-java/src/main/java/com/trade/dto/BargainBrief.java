package com.trade.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 消息页议价面板状态摘要（会话关联商品时返回）。
 * <p>
 * role 为当前登录用户在该议价会话中的角色（BUYER / SELLER），
 * 由后端根据商品 seller_id 与登录用户自动判定，前端无需让用户选择“当前角色”。
 */
@Data
public class BargainBrief {

    /** 议价会话ID（无进行中会话时为空） */
    private Long sessionId;

    /** 会话状态：NEGOTIATING / ACCEPTED / REJECTED（无会话时为 null） */
    private String status;

    /** 当前协商价 */
    private BigDecimal currentPrice;

    /** 当前用户在会话中的角色：BUYER / SELLER */
    private String role;
}

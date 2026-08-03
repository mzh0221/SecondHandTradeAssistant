package com.trade.dto;

import lombok.Data;

/**
 * AI 议价话术请求体：{ sender, context }
 */
@Data
public class AiReplyRequest {

    /** 当前说话方：BUYER / SELLER */
    private String sender;

    /** 最近几条消息拼接文本，作为 AI 上下文 */
    private String context;
}

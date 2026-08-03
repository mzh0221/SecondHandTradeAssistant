package com.trade.dto;

import lombok.Data;

/**
 * 智能提取请求体：{ text }
 */
@Data
public class ExtractRequest {

    /** 待提取的自由文本 */
    private String text;
}

package com.trade.dto;

import lombok.Data;

/**
 * 接受成交请求体：{ content }
 */
@Data
public class AcceptRequest {

    /** 话术内容，如"成交！" */
    private String content;
}

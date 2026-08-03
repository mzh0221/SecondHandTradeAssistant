package com.trade.dto;

import lombok.Data;

/**
 * 拒绝（结束议价）请求体：{ by, content }
 */
@Data
public class RejectRequest {

    /** 拒绝方：BUYER / SELLER */
    private String by;

    /** 话术内容，如"算了，不买了" */
    private String content;
}

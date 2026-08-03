package com.trade.dto;

import lombok.Data;

/**
 * 登录请求：username + password。
 */
@Data
public class LoginRequest {

    /** 登录用户名 */
    private String username;

    /** 密码 */
    private String password;
}

package com.trade.dto;

import lombok.Data;

/**
 * 注册请求：username 登录名 + password 密码 + name 昵称（可选，默认取 username）。
 */
@Data
public class RegisterRequest {

    /** 登录用户名（3~20 位字母数字下划线） */
    private String username;

    /** 昵称（可空，默认取 username） */
    private String name;

    /** 密码（6~32 位） */
    private String password;
}

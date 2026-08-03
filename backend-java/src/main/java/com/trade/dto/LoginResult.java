package com.trade.dto;

import com.trade.entity.User;
import lombok.Data;

/**
 * 登录/注册结果：token + 用户信息（不含密码哈希）。
 */
@Data
public class LoginResult {

    /** 访问令牌（请求头 Authorization: Bearer {token}） */
    private String token;

    /** 用户信息 */
    private User user;

    public LoginResult(String token, User user) {
        this.token = token;
        this.user = user;
    }
}

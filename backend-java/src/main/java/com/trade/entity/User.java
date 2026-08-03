package com.trade.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户实体，对应表 users。
 * 账号体系：username 登录名唯一，passwordHash 为 BCrypt 哈希（序列化时忽略，不外泄），
 * role 区分普通用户（USER）与管理员（ADMIN）。
 */
@Data
public class User {

    /** 角色：普通用户 */
    public static final String ROLE_USER = "USER";

    /** 角色：管理员 */
    public static final String ROLE_ADMIN = "ADMIN";

    /** 用户ID */
    private Long id;

    /** 登录用户名（唯一） */
    private String username;

    /** 昵称/展示名 */
    private String name;

    /** BCrypt 密码哈希（仅服务端使用，不参与 JSON 序列化） */
    @JsonIgnore
    private String passwordHash;

    /** 角色：USER 普通用户 / ADMIN 管理员 */
    private String role;

    /** 头像地址 */
    private String avatar;

    /** 创建时间 */
    private LocalDateTime createdAt;
}

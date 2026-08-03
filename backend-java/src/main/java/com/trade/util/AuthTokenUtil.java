package com.trade.util;

/**
 * 认证令牌工具：从 Authorization 请求头解析 Bearer Token。
 * <p>
 * 统一约定：请求头格式为 {@code Authorization: Bearer {token}}。
 * AuthController / AdminController / UserController 等复用本工具，避免重复实现。
 */
public final class AuthTokenUtil {

    /** Bearer 前缀（含尾部空格） */
    private static final String BEARER_PREFIX = "Bearer ";

    private AuthTokenUtil() {
        // 工具类，禁止实例化
    }

    /**
     * 从 Authorization 头中提取 Bearer token。
     *
     * @param auth Authorization 请求头原始值，可为 null
     * @return token；头部缺失或格式不正确时返回 null
     */
    public static String extract(String auth) {
        if (auth == null || !auth.startsWith(BEARER_PREFIX)) {
            return null;
        }
        String token = auth.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }
}

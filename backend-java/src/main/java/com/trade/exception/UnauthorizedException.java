package com.trade.exception;

/**
 * 未认证异常：需要登录但未登录或登录态失效。
 * 由全局异常处理器统一映射为 code=401。
 */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}

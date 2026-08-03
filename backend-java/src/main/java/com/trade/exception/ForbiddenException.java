package com.trade.exception;

/**
 * 权限不足异常：已登录但无权执行该操作（如普通用户访问管理接口、访问他人数据）。
 * 由全局异常处理器统一映射为 code=403。
 */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}

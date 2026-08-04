package com.trade.config;

import com.trade.dto.Result;
import com.trade.exception.ForbiddenException;
import com.trade.exception.UnauthorizedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理：把业务异常统一转为 Result 结构返回，
 * 保证接口契约 { code, message, data } 恒定。
 * <p>
 * 错误码约定：0 成功；400 参数/业务校验失败；401 未登录或登录态失效；
 * 403 无权限（非管理员/访问他人数据）；409 状态冲突（议价状态机非法操作）；500 服务器内部错误。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 参数/业务校验失败（如商品不存在、出价非法） */
    @ExceptionHandler(IllegalArgumentException.class)
    public Result<Void> handleIllegalArgument(IllegalArgumentException e) {
        return Result.error(400, e.getMessage());
    }

    /** 未登录或登录态失效 */
    @ExceptionHandler(UnauthorizedException.class)
    public Result<Void> handleUnauthorized(UnauthorizedException e) {
        return Result.error(401, e.getMessage());
    }

    /** 无权限（非管理员/访问他人数据） */
    @ExceptionHandler(ForbiddenException.class)
    public Result<Void> handleForbidden(ForbiddenException e) {
        return Result.error(403, e.getMessage());
    }

    /** 状态机非法操作（如终态后再议价） */
    @ExceptionHandler(IllegalStateException.class)
    public Result<Void> handleIllegalState(IllegalStateException e) {
        return Result.error(409, e.getMessage());
    }

    /** 接口路径不存在（Spring Boot 3 对未匹配路径抛 NoResourceFoundException），返回 404 而非 500 */
    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public Result<Void> handleNoResource(org.springframework.web.servlet.resource.NoResourceFoundException e) {
        return Result.error(404, "接口不存在：" + e.getResourcePath());
    }

    /** 兜底异常：不向客户端透传内部细节，完整信息仅记录日志 */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("服务器内部错误", e);
        return Result.error(500, "服务器内部错误，请稍后重试");
    }
}

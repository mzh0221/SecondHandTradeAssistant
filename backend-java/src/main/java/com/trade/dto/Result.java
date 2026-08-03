package com.trade.dto;

import lombok.Data;

/**
 * 统一返回结构：{ code, message, data }
 * code=0 表示成功，非 0 表示失败。
 */
@Data
public class Result<T> {

    /** 状态码：0 成功，非 0 失败 */
    private int code;

    /** 提示信息 */
    private String message;

    /** 业务数据 */
    private T data;

    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.code = 0;
        r.message = "ok";
        r.data = data;
        return r;
    }

    public static <T> Result<T> error(int code, String message) {
        Result<T> r = new Result<>();
        r.code = code;
        r.message = message;
        return r;
    }
}

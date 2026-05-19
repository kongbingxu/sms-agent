package com.br.sms.agentcommon.common;

import com.br.sms.agentcommon.common.enums.ResultCode;
import lombok.Data;

import java.io.Serializable;

/**
 * 统一响应结果类
 * 
 * @author Generated
 */
@Data
public class Result<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 响应码
     */
    private Integer code;

    /**
     * 响应消息
     */
    private String message;

    /**
     * 响应数据
     */
    private T data;

    /**
     * 时间戳
     */
    private Long timestamp;

    public Result() {
        this.timestamp = System.currentTimeMillis();
    }

    public Result(Integer code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.timestamp = System.currentTimeMillis();
    }

    /**
     * 成功响应（与 ResultCode.SUCCESS 一致，用于内部/MQ 等非下游 HTTP 场景）
     */
    public static <T> Result<T> success() {
        return new Result<>(ResultCode.SUCCESS.getValue(), "操作成功", null);
    }

    /**
     * 成功响应（带数据）
     */
    public static <T> Result<T> success(T data) {
        return new Result<>(ResultCode.SUCCESS.getValue(), "操作成功", data);
    }

    /**
     * 成功响应（自定义消息）
     */
    public static <T> Result<T> success(String message, T data) {
        return new Result<>(ResultCode.SUCCESS.getValue(), message, data);
    }

    /**
     * 失败响应（与 ResultCode.FAIL 一致）
     */
    public static <T> Result<T> fail(String message) {
        return new Result<>(ResultCode.FAIL.getValue(), message, null);
    }

    /**
     * 失败响应（自定义码）
     */
    public static <T> Result<T> fail(Integer code, String message) {
        return new Result<>(code, message, null);
    }

    /**
     * 是否成功（与 ResultCode.SUCCESS 一致）
     */
    public boolean isSuccess() {
        return code != null && code.equals(ResultCode.SUCCESS.getValue());
    }
}

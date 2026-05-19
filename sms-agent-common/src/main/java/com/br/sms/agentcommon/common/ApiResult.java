package com.br.sms.agentcommon.common;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * 前端接口统一响应格式（sms 服务与其他服务交互）
 * code 为 String 类型，仅使用规范规定的四个状态码
 *
 * @author Generated
 */
@Schema(description = "统一响应包装，code 为规范状态码，data 为业务数据，message 为提示信息")
@Data
@Accessors(chain = true)
public class ApiResult<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "状态码，如 1-成功、0-失败")
    private String code;
    @Schema(description = "业务数据")
    private T data;
    @Schema(description = "提示信息")
    private String message;

    public static <T> ApiResult<T> success() {
        return new ApiResult<T>().setCode("1").setMessage("操作成功");
    }

    public static <T> ApiResult<T> success(T data) {
        return new ApiResult<T>().setCode("1").setMessage("操作成功").setData(data);
    }

    public static <T> ApiResult<T> success(String message) {
        return new ApiResult<T>().setCode("1").setMessage(message);
    }

    public static <T> ApiResult<T> success(T data, String message) {
        return new ApiResult<T>().setCode("1").setMessage(message).setData(data);
    }

    public static <T> ApiResult<T> fail(String message) {
        return new ApiResult<T>().setCode("0").setMessage(message);
    }

    public static <T> ApiResult<T> fail(String code, String message) {
        return new ApiResult<T>().setCode(code).setMessage(message);
    }

    public static <T> ApiResult<T> fail(String code, String message, T data) {
        return new ApiResult<T>().setCode(code).setMessage(message).setData(data);
    }
}

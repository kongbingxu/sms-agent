package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * 前端接口错误码（String），用于 ApiResult，与 ResultCode 对应
 * 只使用四个枚举值，不允许扩展其他错误码
 *
 * @author Generated
 */
@Getter
public enum ServiceResultEnum {
    SUCCESS("1", "操作成功"),
    FAIL("0", "操作失败"),
    PARAM_ERROR("100003", "参数错误"),
    INTERNAL_SERVER_ERROR("500", "系统异常");

    private final String code;
    private final String message;

    ServiceResultEnum(String code, String message) {
        this.code = code;
        this.message = message;
    }
}

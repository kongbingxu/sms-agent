package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * 发送状态枚举
 *
 * @author Generated
 */
@Getter
public enum SendStatusEnum {

    /**
     * 待发送（已落库待调引擎）
     */
    PENDING_SEND(0, "待发送"),

    /**
     * 发送成功
     */
    SEND_SUCCESS(1, "发送成功"),

    /**
     * 触达成功
     */
    REACH_SUCCESS(2, "触达成功"),

    /**
     * 发送失败
     */
    SEND_FAILED(3, "发送失败"),

    /**
     * 触达失败
     */
    REACH_FAILED(4, "触达失败");

    private final Integer code;
    private final String desc;

    SendStatusEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static SendStatusEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (SendStatusEnum status : values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        return null;
    }
}

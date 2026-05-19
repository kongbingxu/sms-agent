package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * 会话状态枚举
 *
 * @author Generated
 */
@Getter
public enum SessionStatusEnum {

    /**
     * 待回复
     */
    PENDING_REPLY(1, "待回复"),

    /**
     * 交互中
     */
    INTERACTING(2, "交互中"),

    /**
     * 触达失败
     */
    REACH_FAILED(3, "触达失败"),

    /**
     * 手动终止
     */
    MANUAL_TERMINATE(4, "手动终止"),

    /**
     * 发送失败
     */
    SEND_FAILED(5, "发送失败");

    private final Integer code;
    private final String desc;

    SessionStatusEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static SessionStatusEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (SessionStatusEnum status : values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        return null;
    }
}

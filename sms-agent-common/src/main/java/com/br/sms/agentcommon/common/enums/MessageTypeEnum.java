package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * 消息类型枚举
 * 
 * @author Generated
 */
@Getter
public enum MessageTypeEnum {

    /**
     * 发送
     */
    SEND(1, "发送"),

    /**
     * 接收
     */
    RECEIVE(2, "接收");

    private final Integer code;
    private final String desc;

    MessageTypeEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static MessageTypeEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (MessageTypeEnum type : values()) {
            if (type.getCode().equals(code)) {
                return type;
            }
        }
        return null;
    }
}

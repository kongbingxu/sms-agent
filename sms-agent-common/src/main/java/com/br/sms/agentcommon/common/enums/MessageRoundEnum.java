package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * 短信消息轮次（sms_message.round），与首轮触达、首轮上下行统计等对齐
 */
@Getter
public enum MessageRoundEnum {

    FIRST(1, "第1轮");

    private final Integer code;
    private final String desc;

    MessageRoundEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}

package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * 短信任务来源（sms_task.source）
 */
@Getter
public enum SmsTaskSourceEnum {

    /** 本系统（交互短信任务页创建/复制等） */
    SMS_AGENT(1, "sms-agent"),

    /** 外呼开放接口 outbound-api */
    OUTBOUND_API(2, "outbound-api");

    private final Integer code;
    private final String label;

    SmsTaskSourceEnum(Integer code, String label) {
        this.code = code;
        this.label = label;
    }

    public static SmsTaskSourceEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (SmsTaskSourceEnum e : values()) {
            if (e.getCode().equals(code)) {
                return e;
            }
        }
        return null;
    }
}

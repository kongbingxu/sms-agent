package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * LLM 调用日志（sms_llm_log.status）调用状态
 */
@Getter
public enum LlmInvokeStatusEnum {

    SUCCESS(1, "成功"),
    FAIL(2, "失败");

    private final Integer code;
    private final String desc;

    LlmInvokeStatusEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static LlmInvokeStatusEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (LlmInvokeStatusEnum e : values()) {
            if (e.getCode().equals(code)) {
                return e;
            }
        }
        return null;
    }
}

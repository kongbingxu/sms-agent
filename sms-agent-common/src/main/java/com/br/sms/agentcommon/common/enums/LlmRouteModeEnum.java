package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * 大模型路由模式（sms_agent_prompt_route.route_mode、sms_llm_log.route_mode 等）
 */
@Getter
public enum LlmRouteModeEnum {

    AI_ENGINE(1, "AI引擎"),
    BAIGONG(2, "百工");

    private final Integer code;
    private final String desc;

    LlmRouteModeEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static LlmRouteModeEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (LlmRouteModeEnum e : values()) {
            if (e.getCode().equals(code)) {
                return e;
            }
        }
        return null;
    }

    /** 未指定路由模式或指定为 AI 引擎时，需校验 llm_merchant_id */
    public static boolean requiresLlmMerchantId(Integer routeMode) {
        return routeMode == null || AI_ENGINE.code.equals(routeMode);
    }
}

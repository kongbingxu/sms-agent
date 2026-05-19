package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * LLM调用类型枚举
 * 
 * @author Generated
 */
@Getter
public enum LlmTypeEnum {

    /**
     * 决策选择模板
     */
    DECISION("DECISION", "决策选择模板"),

    /**
     * 对话总结
     */
    SUMMARY("SUMMARY", "对话总结"),

    /**
     * AI打标
     */
    TAGGING("TAGGING", "AI打标"),

    /**
     * 规则生成
     */
    RULE_GEN("RULE_GEN", "规则生成");

    private final String code;
    private final String desc;

    LlmTypeEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static LlmTypeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }
        for (LlmTypeEnum type : values()) {
            if (type.getCode().equals(code)) {
                return type;
            }
        }
        return null;
    }
}

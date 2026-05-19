package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * 标签来源枚举
 * 
 * @author Generated
 */
@Getter
public enum TagSourceEnum {

    /**
     * 手动绑定
     */
    MANUAL(1, "手动绑定"),

    /**
     * AI打标
     */
    AI(2, "AI打标");

    private final Integer code;
    private final String desc;

    TagSourceEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static TagSourceEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (TagSourceEnum source : values()) {
            if (source.getCode().equals(code)) {
                return source;
            }
        }
        return null;
    }
}

package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * 策略/编排快照等 is_effective 是否生效
 */
@Getter
public enum EffectiveStatusEnum {

    INACTIVE(0, "未生效"),
    ACTIVE(1, "生效");

    private final Integer code;
    private final String desc;

    EffectiveStatusEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static EffectiveStatusEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (EffectiveStatusEnum e : values()) {
            if (e.getCode().equals(code)) {
                return e;
            }
        }
        return null;
    }
}

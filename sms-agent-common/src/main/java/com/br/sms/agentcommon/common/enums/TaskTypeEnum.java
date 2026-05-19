package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * 任务类型枚举
 * 
 * @author Generated
 */
@Getter
public enum TaskTypeEnum {

    /**
     * 实时任务
     */
    REALTIME(1, "实时"),

    /**
     * 定时任务
     */
    SCHEDULED(2, "定时");

    private final Integer code;
    private final String desc;

    TaskTypeEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static TaskTypeEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (TaskTypeEnum type : values()) {
            if (type.getCode().equals(code)) {
                return type;
            }
        }
        return null;
    }
}

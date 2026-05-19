package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * 案件状态枚举
 *
 * @author Generated
 */
@Getter
public enum CaseStatusEnum {

    /**
     * 待处理
     */
    PENDING(0, "待处理"),

    /**
     * 手动终止
     */
    MANUAL_TERMINATE(4, "手动终止"),

    /**
     * 数据异常
     */
    DATA_EXCEPTION(10, "数据异常"),

    /**
     * 处理完成
     */
    PROCESS_COMPLETED(11, "处理完成"),

    /**
     * 数据重复
     */
    DUPLICATE_DATA(12, "数据重复");

    private final Integer code;
    private final String desc;

    CaseStatusEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static CaseStatusEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (CaseStatusEnum status : values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        return null;
    }
}

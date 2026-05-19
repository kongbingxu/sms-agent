package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * 内部结果码（Integer），用于 Service 层或内部 Result
 *
 * @author Generated
 */
@Getter
public enum ResultCode {
    SUCCESS(1),
    FAIL(0),
    PARAM_ERROR(100003),
    INTERNAL_SERVER_ERROR(500);

    private final Integer value;

    ResultCode(Integer value) {
        this.value = value;
    }
}

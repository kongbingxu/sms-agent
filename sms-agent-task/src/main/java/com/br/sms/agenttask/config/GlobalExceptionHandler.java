package com.br.sms.agenttask.config;

import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.Result;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器
 *
 * @author Generated
 */
@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final AlarmApiClient alarmClient;

    /**
     * 处理运行时异常（与 web 一致：warn + sendAlarm，避免与 AlarmAppender 对 log.error 重复告警）
     */
    @ExceptionHandler(RuntimeException.class)
    public Result<?> handleRuntimeException(RuntimeException e) {
        AlarmApiClient.logErrorAndAlarm(log, alarmClient, "运行时异常", "全局未捕获异常",
                AlarmSendCodeEnum.GLOBAL_EXCEPTION.getCode(), e);
        return Result.fail(e.getMessage());
    }

    /**
     * 处理其他异常
     */
    @ExceptionHandler(Exception.class)
    public Result<?> handleException(Exception e) {
        AlarmApiClient.logErrorAndAlarm(log, alarmClient, "系统异常", "全局未捕获异常",
                AlarmSendCodeEnum.GLOBAL_EXCEPTION.getCode(), e);
        return Result.fail("系统异常，请联系管理员");
    }
}

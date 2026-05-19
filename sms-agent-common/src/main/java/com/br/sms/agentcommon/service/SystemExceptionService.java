package com.br.sms.agentcommon.service;

import ch.qos.logback.classic.spi.ThrowableProxy;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.util.IpUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 系统异常告警服务，供 AlarmAppender 拦截 log.error 时调用。
 */
@Service
@RequiredArgsConstructor
public class SystemExceptionService {

    private final AlarmApiClient alarmClient;

    /**
     * 发送带堆栈的系统异常告警
     *
     * @param loggerName     日志 logger 名称
     * @param message        日志消息
     * @param appName        应用名称（如 sms-agent-web / sms-agent-task）
     * @param throwableProxy 异常堆栈代理
     */
    public void sendAlarmPrintStack(String loggerName, String message, String appName, ThrowableProxy throwableProxy) {
        String content = String.format("host: %s\nlogger: %s\nmessage: %s",
                IpUtil.getHostName(), loggerName, message);
        String title = appName + "系统异常告警";
        alarmClient.sendAlarmPrintStack(content, title, AlarmSendCodeEnum.GLOBAL_EXCEPTION.getCode(), throwableProxy);
    }
}

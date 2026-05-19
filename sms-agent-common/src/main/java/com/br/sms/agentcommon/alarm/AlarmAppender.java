package com.br.sms.agentcommon.alarm;

import ch.qos.logback.classic.spi.LoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxy;
import ch.qos.logback.core.rolling.RollingFileAppender;
import com.br.sms.agentcommon.service.SystemExceptionService;
import com.br.sms.agentcommon.util.ApplicationContextHolder;
import lombok.extern.slf4j.Slf4j;

/**
 * 增强的 RollingFileAppender：拦截 ERROR 日志，除写文件外还调用 sendAlarmPrintStack 发送告警。
 * 用于捕获框架层面的异常（Spring、MyBatis、Tomcat 等）并触发钉钉告警。
 */
@Slf4j
public class AlarmAppender<E> extends RollingFileAppender<E> {

    /** 应用名称，可从 logback 配置注入；默认 sms-agent */
    private String appName = "sms-agent";

    public void setAppName(String appName) {
        this.appName = appName;
    }

    @Override
    protected void subAppend(E eventObject) {
        super.subAppend(eventObject);
        if (eventObject instanceof LoggingEvent) {
            LoggingEvent event = (LoggingEvent) eventObject;
            ThrowableProxy throwableProxy = (ThrowableProxy) event.getThrowableProxy();
            String loggerName = event.getLoggerName();
            String formattedMessage = event.getFormattedMessage();

            StringBuilder content = new StringBuilder(formattedMessage);
            if (throwableProxy != null) {
                Throwable t = throwableProxy.getThrowable();
                if (t != null) {
                    content.append(" ----- ").append(t.getMessage());
                }
            }

            try {
                SystemExceptionService service = ApplicationContextHolder.getBean(SystemExceptionService.class);
                if (service != null) {
                    service.sendAlarmPrintStack(loggerName, content.toString(), appName, throwableProxy);
                }
            } catch (Exception e) {
                log.warn("AlarmAppender 发送告警失败", e);
            }
        }
    }
}

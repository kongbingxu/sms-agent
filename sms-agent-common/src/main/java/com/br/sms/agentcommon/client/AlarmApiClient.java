package com.br.sms.agentcommon.client;

import ch.qos.logback.classic.spi.ThrowableProxy;
import com.alibaba.fastjson.JSONObject;
import com.br.common.log.AlertLog;
import com.br.sms.agentcommon.util.IpUtil;
import io.micrometer.common.util.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.lang.Nullable;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Service;


/**
 * 发送邮件客户端
 *
 * @author 10400
 * @create 2017-06-27 13:33
 */
@Service
public class AlarmApiClient implements ApplicationContextAware {

    private static ApplicationContext context = null;
    private static final Logger log = LoggerFactory.getLogger(AlarmApiClient.class);


    private static String PROD = "prod";
    private static String PRE = "pre";
    private static String DEV = "dev";

    /**
     * 发送邮件
     *
     * @param content
     * @param title
     * @param exceptionCode
     */
    public void sendAlarm(String content, String title, String exceptionCode) {
        String activeEnv = getActiveProfile();
        String enviroment = "";
        if (DEV.equals(activeEnv) || PRE.equals(activeEnv)) {
            enviroment = "预发";
        } else if (PROD.equals(activeEnv)) {
            enviroment = "生产";
        }
        String hostName = IpUtil.getHostName();
        if (StringUtils.isNotEmpty(title)) {
            title = "【" + enviroment + "】" + hostName + title;
        } else {
            title = "【" + enviroment + "】" + hostName + JSONObject.parseObject(content).getString("serverName");
        }
        try {
            String msg = AlertLog.buildWarnMessage(exceptionCode, content, title);
            log.warn(msg);
        } catch (Exception e) {
            log.warn("发送邮件异常", e);
        }
    }

    /**
     * 发送带堆栈的告警（供 AlarmAppender 拦截 log.error 时调用）
     *
     * @param content        告警内容
     * @param title          告警标题
     * @param exceptionCode  告警码
     * @param throwableProxy 异常堆栈代理
     */
    public void sendAlarmPrintStack(String content, String title, String exceptionCode, ThrowableProxy throwableProxy) {
        StringBuilder sb = new StringBuilder(content);
        if (throwableProxy != null) {
            Throwable t = throwableProxy.getThrowable();
            if (t != null) {
                sb.append("\n").append(t.getClass().getName()).append(": ").append(t.getMessage());
                StackTraceElement[] stack = t.getStackTrace();
                int maxLines = Math.min(stack.length, 10);
                for (int i = 0; i < maxLines; i++) {
                    sb.append("\n\tat ").append(stack[i]);
                }
                if (stack.length > maxLines) {
                    sb.append("\n\t... ").append(stack.length - maxLines).append(" more");
                }
            }
        }
        sendAlarm(sb.toString(), title, exceptionCode);
    }

    /**
     * 记录错误日志并发送告警。alarmClient 为 null 时仅打日志。
     * 用于统一 log.error + sendAlarm，避免漏告警。
     *
     * @param log          当前类 Logger
     * @param alarmClient  告警客户端，可为 null
     * @param message      日志与告警内容描述
     * @param title        告警标题
     * @param exceptionCode AlarmSendCodeEnum.xxx.getCode()
     * @param throwable    异常，可为 null
     */
    public static void logErrorAndAlarm(Logger log, @Nullable AlarmApiClient alarmClient,
                                       String message, String title, String exceptionCode,
                                       @Nullable Throwable throwable) {
        if (throwable != null) {
            log.warn(message, throwable);
        } else {
            log.warn(message);
        }
        if (alarmClient != null) {
            String content = message + (throwable != null ? (" " + throwable.getMessage()) : "");
            alarmClient.sendAlarm(content, title, exceptionCode);
        }
    }

    /**
     * 记录错误日志并发送告警（带 2 个占位参数）。alarmClient 为 null 时仅打日志。
     */
    public static void logErrorAndAlarm(Logger log, @Nullable AlarmApiClient alarmClient,
                                       String message, String title, String exceptionCode,
                                       Object arg1, Object arg2, @Nullable Throwable throwable) {
        if (throwable != null) {
            log.warn(message, arg1, arg2, throwable);
        } else {
            log.warn(message, arg1, arg2);
        }
        if (alarmClient != null) {
            String content = message + " " + arg1 + " " + arg2 + (throwable != null ? (" " + throwable.getMessage()) : "");
            alarmClient.sendAlarm(content, title, exceptionCode);
        }
    }

    /**
     * 获取当前环境（prod/pre/dev 等）。无 profile 时返回 "default"，避免 getActiveProfiles()[0] 空数组越界。
     */
    public static String getActiveProfile() {
        if (context == null) {
            return "default";
        }
        String[] profiles = context.getEnvironment().getActiveProfiles();
        if (profiles == null || profiles.length == 0) {
            return "default";
        }
        return profiles[0];
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        setStaticContext(applicationContext);
    }

    private static void setStaticContext(ApplicationContext applicationContext) {
        context = applicationContext;
    }
}

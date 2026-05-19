package com.br.sms.agentcommon.aop;

import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 可重试切面：拦截带 {@link Retryable} 的方法，在抛出 {@link RetryableException} 时按注解配置重试。
 * 重试次数用尽后在本切面统一告警（含入参摘要与异常详情），再重新抛出异常。
 * <p>
 * 调用方若在外层 catch (Exception e)，应判断 {@code e instanceof RetryableException} 时不再 sendAlarm，
 * 避免与切面告警重复（见 TemplateSyncServiceImpl）。
 *
 * @author Generated
 */
@Slf4j
@Aspect
@Component
@Order(1)
public class RetryAspect {

    private static final int ARG_STRING_MAX_LEN = 200;

    @Autowired(required = false)
    private AlarmApiClient alarmClient;

    @Around("@annotation(retryable)")
    public Object around(ProceedingJoinPoint pjp, Retryable retryable) throws Throwable {
        int maxAttempts = 1 + Math.max(0, retryable.retries());
        long intervalMs = Math.max(0, retryable.intervalMs());
        String methodName = methodName(pjp);
        Throwable lastThrowable = null;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                return pjp.proceed();
            } catch (Throwable e) {
                lastThrowable = e;
                if (!(e instanceof RetryableException)) {
                    throw e;
                }
                if (attempt >= maxAttempts) {
                    String argsSummary = formatArgsSummary(pjp.getArgs());
                    String exceptionDetail = formatExceptionDetail(e);
                    String content = String.format("method=%s attempt=%s maxAttempts=%s args=%s exception=%s",
                            methodName, attempt, maxAttempts, argsSummary, exceptionDetail);
                    if (alarmClient != null) {
                        alarmClient.sendAlarm(content, "接口异常重试耗尽", AlarmSendCodeEnum.RETRY_EXHAUSTED.getCode());
                    }
                    throw e;
                }
                log.warn("可重试异常，即将重试，method: {}, attempt: {}, nextInMs: {}", methodName, attempt, intervalMs);
                try {
                    Thread.sleep(intervalMs);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RetryableException("重试间隔被中断", ie);
                }
            }
        }
        if (lastThrowable != null) {
            throw lastThrowable;
        }
        return pjp.proceed();
    }

    private static String methodName(ProceedingJoinPoint pjp) {
        if (pjp.getSignature() instanceof MethodSignature ms) {
            return ms.getDeclaringTypeName() + "#" + ms.getName();
        }
        return pjp.getSignature().getName();
    }

    private static String formatArgsSummary(Object[] args) {
        if (args == null || args.length == 0) {
            return "[]";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < args.length; i++) {
            if (i > 0) {
                sb.append(",");
            }
            Object arg = args[i];
            if (arg == null) {
                sb.append("null");
            } else {
                String str = arg.toString();
                if (str.length() > ARG_STRING_MAX_LEN) {
                    sb.append(str, 0, ARG_STRING_MAX_LEN).append("...");
                } else {
                    sb.append(str);
                }
            }
        }
        return sb.toString();
    }

    private static String formatExceptionDetail(Throwable e) {
        String msg = e.getClass().getName() + ": " + (e.getMessage() != null ? e.getMessage() : "");
        if (e.getCause() != null) {
            Throwable c = e.getCause();
            msg += "; cause=" + c.getClass().getName() + ": " + (c.getMessage() != null ? c.getMessage() : "");
        }
        return msg;
    }
}

package com.br.sms.agentcommon.aop;

/**
 * 可重试异常：方法抛出此异常时，由 {@link RetryAspect} 按注解配置进行重试。
 *
 * @author Generated
 */
public class RetryableException extends RuntimeException {

    public RetryableException(String message) {
        super(message);
    }

    public RetryableException(String message, Throwable cause) {
        super(message, cause);
    }

    public RetryableException(Throwable cause) {
        super(cause);
    }
}

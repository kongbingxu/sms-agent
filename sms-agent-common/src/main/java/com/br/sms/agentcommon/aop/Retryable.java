package com.br.sms.agentcommon.aop;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 方法级重试注解：当方法抛出 {@link RetryableException} 时按配置重试。
 * 不配置时默认重试 2 次、间隔 200ms。
 *
 * @author Generated
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Retryable {

    /** 重试次数（不含首次调用），默认 2 */
    int retries() default 2;

    /** 重试间隔毫秒，默认 200 */
    long intervalMs() default 500;
}

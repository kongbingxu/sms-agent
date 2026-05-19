package com.br.sms.agentcommon.aop;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * MQ 消费幂等：要求方法第一个参数为完整消息体 JSON 字符串，且含幂等键字段。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface MqIdempotent {

    /**
     * JSON 根节点幂等字段名
     */
    String idempotentKeyField() default "idempotentKey";
}

package com.br.sms.agentcommon.aop;

import com.br.sms.agentcommon.entity.SmsMqIdempotent;
import com.br.sms.agentcommon.mq.MqIdempotentContext;
import com.br.sms.agentcommon.service.MqIdempotentService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * MQ 消费幂等切面：先插入幂等行，冲突则按 is_finished 分支；成功后再标记完成。
 */
@Slf4j
@Aspect
@Component
@Order(0)
@RequiredArgsConstructor
public class MqIdempotentAspect {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final MqIdempotentService mqIdempotentService;

    @Around("@annotation(mqIdempotent)")
    public Object aroundMqIdempotent(ProceedingJoinPoint joinPoint, MqIdempotent mqIdempotent) throws Throwable {
        Object[] args = joinPoint.getArgs();
        if (args == null || args.length == 0 || !(args[0] instanceof String)) {
            log.warn("MqIdempotent 要求首参为 String 消息体，当前无法解析幂等键");
            throw new IllegalStateException("MQ idempotent: first argument must be String message body");
        }
        String msgBody = (String) args[0];
        Long idempotentKey = extractIdempotentKey(msgBody, mqIdempotent.idempotentKeyField());
        if (idempotentKey == null) {
            log.warn("MQ 消息体缺少可解析的幂等键，body={}", msgBody);
            throw new IllegalStateException("MQ idempotent key missing");
        }

        LocalDate today = LocalDate.now();
        int createDate = today.getYear() * 10_000 + today.getMonthValue() * 100 + today.getDayOfMonth();

        SmsMqIdempotent row = new SmsMqIdempotent();
        row.setIdempotentKey(idempotentKey);
        row.setTag(MqIdempotentContext.getTag());
        row.setApiCode(MqIdempotentContext.getApiCode());
        row.setIsFinished(0);
        row.setIsDelete(0);
        row.setCreateDate(createDate);

        Long recordId;
        if (mqIdempotentService.insertIfAbsent(row)) {
            recordId = row.getId();
        } else {
            SmsMqIdempotent existing = mqIdempotentService.findByIdempotentKey(idempotentKey);
            if (existing == null) {
                log.error("幂等键冲突后未查到记录，idempotentKey={}", idempotentKey);
                throw new IllegalStateException("MQ idempotent row missing after duplicate key");
            }
            if (existing.getIsFinished() != null && existing.getIsFinished() == 1) {
                log.warn("MQ 幂等短路：已处理完成，idempotentKey={}", idempotentKey);
                return null;
            }
            recordId = existing.getId();
        }

        try {
            Object result = joinPoint.proceed();
            mqIdempotentService.markFinished(recordId, MqIdempotentContext.getApiCode());
            return result;
        } catch (Throwable t) {
            throw t;
        }
    }

    public static Long extractIdempotentKey(String msgBody, String fieldName) {
        if (msgBody == null || msgBody.isBlank()) {
            return null;
        }
        String trim = msgBody.trim();
        if (trim.startsWith("{")) {
            try {
                JsonNode root = OBJECT_MAPPER.readTree(trim);
                JsonNode keyNode = root.get(fieldName);
                if (keyNode != null && keyNode.isNumber()) {
                    return keyNode.longValue();
                }
                JsonNode messageId = root.get("messageId");
                if (messageId != null && messageId.isNumber()) {
                    return messageId.longValue();
                }
            } catch (Exception e) {
                log.warn("解析 MQ JSON 幂等键失败: {}", e.getMessage());
                return null;
            }
            return null;
        }
        try {
            return Long.parseLong(trim);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

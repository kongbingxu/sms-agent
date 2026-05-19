package com.br.sms.agenttask.consumer;

import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.mq.MqIdempotentContext;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.function.Consumer;

/**
 * RocketMqConsumerService
 *
 * @author lixiang
 * @since 2024-11-12
 */
@Slf4j
@Service
public class RocketMqConsumerService {
    @Autowired(required = false)
    private AlarmApiClient alarmClient;

    /**
     * RocketMQ消费端 重试、延时队列、消息幂等、服务异常退出后，消费消息的重试机制。
     * 仅抛异常时重投；业务校验失败在业务方法内打日志并告警，不抛异常则不重试。
     *
     * @param messageExt 消息体
     * @param method     业务方法（void，不返回值）
     * @param t          入参
     */
    public <T> void consumerRun(MessageExt messageExt, Consumer<T> method, T t) {
        String keys = messageExt.getKeys();
        String topic = messageExt.getTopic();
        String tags = messageExt.getTags();
        String msgId = messageExt.getMsgId();

        try {
            MqIdempotentContext.setTag(messageExt.getTags());
            method.accept(t);
        } catch (Exception e) {
            String errorMsg = String.format(
                    "RocketMQ消费异常，会自动重投: %s %ntopic:%s, Tags:%s, keys:%s, msgId:%s, message:%s",
                    e.getMessage(), topic, tags, keys, msgId, t);
            if (alarmClient != null) {
                alarmClient.sendAlarm(errorMsg, "RocketMQ消费异常", AlarmSendCodeEnum.ROCKETMQ_CONSUMER_ERROR.getCode());
            }
            throw new RuntimeException(errorMsg, e);
        } finally {
            MqIdempotentContext.clear();
        }
    }
}

package com.br.sms.agentweb.util;

import com.br.rocketmq.rocketmq.template.RocketMqTemplate;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendResult;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * RocketMQ 生产者工具类：同步发送（非延时 / 按秒延时）
 * <p>规范：{@link #syncSend} 非延时，{@link #syncSendDelaySecond} 按秒延时。</p>
 *
 * @author Generated
 */
@Slf4j
@Component
public class RocketMQProducer {
    @Resource
    private RocketMqTemplate template;

    /**
     * 同步发送（非延时）
     *
     * @param topic Topic
     * @param tag   Tag
     * @param msg   消息体（会作为 payload 序列化）
     * @return 发送结果
     */
    public <T> SendResult syncSend(String topic, String tag, T msg) {
        Message<?> build = MessageBuilder.withPayload(msg).build();
        return template.syncSendMessage(topic, tag, build);
    }

    /**
     * 同步发送延时消息（延时时间单位：秒）
     *
     * @param topic     Topic
     * @param tag       Tag
     * @param msg       消息体
     * @param delayTime 延时秒数
     * @return 发送结果
     */
    public <T> SendResult syncSendDelaySecond(String topic, String tag, T msg, long delayTime) {
        Message<?> build = MessageBuilder.withPayload(msg).build();
        return template.syncSendDelaySecond(topic, tag, build, delayTime);
    }
}

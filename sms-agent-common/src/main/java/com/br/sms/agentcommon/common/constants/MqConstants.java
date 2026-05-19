package com.br.sms.agentcommon.common.constants;

/**
 * RocketMQ 常量（Topic、Tag、ConsumerGroup）
 *
 * @author Generated
 */
public final class MqConstants {

    private MqConstants() {
    }

    /** 用户回复延时消息 Topic */
    public static final String TOPIC_USER_REPLY = "sms_user_reply_topic";

    /** 用户回复消息 Tag */
    public static final String TAG_USER_REPLY = "user_reply";

    /** 用户回复消费者组 */
    public static final String CONSUMER_GROUP_USER_REPLY = "sms-user-reply-consumer-group";
}

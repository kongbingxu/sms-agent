package com.br.sms.agenttask.consumer;

import com.br.rocketmq.rocketmq.listener.BaseMqMessageListener;
import com.br.sms.agentcommon.common.constants.MqConstants;
import com.br.sms.agenttask.service.ReplyProcessService;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.nio.charset.StandardCharsets;

/**
 * 用户回复延时消息消费者（2 分钟后触发）
 *
 * @author Generated
 */
@Slf4j
@Service
@RocketMQMessageListener(topic = MqConstants.TOPIC_USER_REPLY,
        consumerGroup = MqConstants.CONSUMER_GROUP_USER_REPLY,
        selectorExpression = MqConstants.TAG_USER_REPLY,
        consumeThreadNumber = 5, consumeThreadMax = 10, awaitTerminationMillisWhenShutdown = 10000, maxReconsumeTimes = 16)
public class UserReplyMQConsumer extends BaseMqMessageListener implements RocketMQListener<MessageExt> {

    @Resource
    private RocketMqConsumerService consumerService;

    @Resource
    private ReplyProcessService replyProcessService;

    @Override
    protected String consumerName() {
        return "UserReplyMQConsumer";
    }

    @Override
    protected void handleMessage(MessageExt messageExt) {
        String msgBody = new String(messageExt.getBody(), StandardCharsets.UTF_8);
        log.warn("UserReplyMQConsumer：storeTimestamp[{}]msgId[{}]brokerName[{}]topic[{}]tags[{}]获取消息成功:{}",
                messageExt.getStoreTimestamp(), messageExt.getMsgId(),
                messageExt.getBrokerName(), messageExt.getTopic(),
                messageExt.getTags(), msgBody);

        consumerService.consumerRun(messageExt, replyProcessService::process, msgBody);
    }

    @Override
    protected void overMaxRetryTimesMessage(MessageExt messageExt) {

    }

    @Override
    protected boolean isThrowException() {
        return true;
    }

    @Override
    public void onMessage(MessageExt messageExt) {
        super.dispatchMessage(messageExt);
    }
}

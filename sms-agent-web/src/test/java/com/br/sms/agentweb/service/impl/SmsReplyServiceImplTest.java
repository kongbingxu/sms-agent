package com.br.sms.agentweb.service.impl;

import com.alibaba.fastjson.JSON;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.constants.MqConstants;
import com.br.sms.agentcommon.dto.UserReplyMqPayload;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.common.enums.SessionStatusEnum;
import com.br.sms.agentcommon.entity.SmsAgentConfig;
import com.br.sms.agentcommon.entity.SmsMessage;
import com.br.sms.agentcommon.entity.SmsSession;
import com.br.sms.agentcommon.entity.SmsStrategy;
import com.br.sms.agentcommon.entity.SmsTask;
import com.br.sms.agentcommon.mapper.SmsAgentConfigMapper;
import com.br.sms.agentcommon.mapper.SmsMessageMapper;
import com.br.sms.agentcommon.mapper.SmsSessionMapper;
import com.br.sms.agentcommon.mapper.SmsStrategyMapper;
import com.br.sms.agentcommon.mapper.SmsTaskMapper;
import com.br.sms.agentcommon.service.SmsAgentDefaultConfigReader;
import com.br.sms.agentweb.dto.UserReplyCallbackDTO;
import com.br.sms.agentweb.util.RocketMQProducer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

/**
 * 用户回复服务：校验 requestId/replyContent；按发送消息反查 session；单次 insert。
 */
@ExtendWith(MockitoExtension.class)
class SmsReplyServiceImplTest {

    private static UserReplyCallbackDTO okDto() {
        UserReplyCallbackDTO d = new UserReplyCallbackDTO();
        d.setApiCode("3700001");
        d.setRequestId("REQ_SNOWFLAKE_001");
        d.setReplyContent("好的，我知道了");
        d.setReplyTime("2026-02-28 14:30:00");
        return d;
    }

    @Mock
    private SmsSessionMapper sessionMapper;
    @Mock
    private SmsTaskMapper taskMapper;
    @Mock
    private SmsStrategyMapper strategyMapper;
    @Mock
    private SmsAgentConfigMapper agentConfigMapper;
    @Mock
    private SmsMessageMapper messageMapper;
    @Mock
    private RocketMQProducer rocketMQProducer;
    @Mock
    private AlarmApiClient alarmClient;
    @Mock
    private SmsAgentDefaultConfigReader defaultConfigReader;

    @InjectMocks
    private SmsReplyServiceImpl smsReplyService;

    @Test
    @DisplayName("正常：查到发送消息且有 sessionId — insert、更新会话、发 MQ")
    void receiveUserReply_success() {
        when(defaultConfigReader.isAiReplyMqEnabled()).thenReturn(true);
        when(defaultConfigReader.getAiReplyGapSeconds()).thenReturn(120L);
        SmsSession openSession = new SmsSession();
        openSession.setId(100L);
        openSession.setTaskId(10L);
        openSession.setStatus(SessionStatusEnum.INTERACTING.getCode());
        when(sessionMapper.selectById(100L)).thenReturn(openSession);
        SmsTask task = new SmsTask();
        task.setId(10L);
        task.setStrategyId(1L);
        when(taskMapper.selectById(10L)).thenReturn(task);
        SmsStrategy strategy = new SmsStrategy();
        strategy.setId(1L);
        strategy.setAgentConfigId(88L);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        SmsAgentConfig agentCfg = new SmsAgentConfig();
        agentCfg.setId(88L);
        when(agentConfigMapper.selectById(88L)).thenReturn(agentCfg);
        when(messageMapper.selectOne(any())).thenAnswer(invocation -> {
            SmsMessage sendMsg = new SmsMessage();
            sendMsg.setId(50L);
            sendMsg.setSessionId(100L);
            sendMsg.setPhone("13800138000");
            sendMsg.setTaskId(10L);
            sendMsg.setRound(3);
            sendMsg.setApiCode("3700001");
            sendMsg.setRequestId("REQ_SNOWFLAKE_001");
            return sendMsg;
        });

        doAnswer(invocation -> {
            SmsMessage m = invocation.getArgument(0, SmsMessage.class);
            m.setId(1L);
            return 1;
        }).when(messageMapper).insert(any(SmsMessage.class));

        assertThat(smsReplyService.receiveUserReply(okDto())).isEqualTo("success");

        verify(messageMapper).selectOne(any());
        ArgumentCaptor<SmsMessage> ins = ArgumentCaptor.forClass(SmsMessage.class);
        verify(messageMapper).insert(ins.capture());
        assertThat(ins.getValue().getSessionId()).isEqualTo(100L);
        assertThat(ins.getValue().getRound()).isEqualTo(3);
        assertThat(ins.getValue().getContent()).isEqualTo("好的，我知道了");

        verify(sessionMapper).update(isNull(), any());
        ArgumentCaptor<String> mqPayloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(rocketMQProducer).syncSendDelaySecond(
                eq(MqConstants.TOPIC_USER_REPLY), eq(MqConstants.TAG_USER_REPLY), mqPayloadCaptor.capture(), eq(120L));
        UserReplyMqPayload mqPayload = JSON.parseObject(mqPayloadCaptor.getValue(), UserReplyMqPayload.class);
        assertThat(mqPayload.getMessageId()).isEqualTo(1L);
        assertThat(mqPayload.getIdempotentKey()).isNotNull();
        assertThat(mqPayload.getIdempotentKey()).isNotEqualTo(mqPayload.getMessageId());
    }

    @Test
    @DisplayName("AI_REPLY_SWITCH 关闭：不发 MQ")
    void receiveUserReply_switchOff_noMq() {
        when(defaultConfigReader.isAiReplyMqEnabled()).thenReturn(false);
        SmsSession openSession = new SmsSession();
        openSession.setId(100L);
        openSession.setStatus(SessionStatusEnum.PENDING_REPLY.getCode());
        when(sessionMapper.selectById(100L)).thenReturn(openSession);
        when(messageMapper.selectOne(any())).thenAnswer(invocation -> {
            SmsMessage sendMsg = new SmsMessage();
            sendMsg.setId(50L);
            sendMsg.setSessionId(100L);
            sendMsg.setPhone("13800138000");
            sendMsg.setTaskId(10L);
            sendMsg.setRound(3);
            sendMsg.setApiCode("3700001");
            sendMsg.setRequestId("REQ_SNOWFLAKE_001");
            return sendMsg;
        });
        doAnswer(invocation -> {
            SmsMessage m = invocation.getArgument(0, SmsMessage.class);
            m.setId(1L);
            return 1;
        }).when(messageMapper).insert(any(SmsMessage.class));

        assertThat(smsReplyService.receiveUserReply(okDto())).isEqualTo("success");

        verify(rocketMQProducer, never()).syncSendDelaySecond(any(), any(), any(), anyLong());
        verify(defaultConfigReader, never()).getAiReplyGapSeconds();
    }

    @Test
    @DisplayName("会话已手动终止：已 insert，不更新会话、不发 MQ")
    void receiveUserReply_sessionManualTerminated() {
        SmsSession terminated = new SmsSession();
        terminated.setId(100L);
        terminated.setStatus(SessionStatusEnum.MANUAL_TERMINATE.getCode());
        when(sessionMapper.selectById(100L)).thenReturn(terminated);
        when(messageMapper.selectOne(any())).thenAnswer(invocation -> {
            SmsMessage sendMsg = new SmsMessage();
            sendMsg.setId(50L);
            sendMsg.setSessionId(100L);
            sendMsg.setPhone("13800138000");
            sendMsg.setTaskId(10L);
            sendMsg.setRound(3);
            sendMsg.setApiCode("3700001");
            sendMsg.setRequestId("REQ_SNOWFLAKE_001");
            return sendMsg;
        });
        doAnswer(invocation -> {
            SmsMessage m = invocation.getArgument(0, SmsMessage.class);
            m.setId(1L);
            return 1;
        }).when(messageMapper).insert(any(SmsMessage.class));

        assertThat(smsReplyService.receiveUserReply(okDto())).isEqualTo("success");

        verify(sessionMapper).selectById(100L);
        verify(sessionMapper).update(isNull(), any());
        verify(rocketMQProducer, never()).syncSendDelaySecond(any(), any(), any(), anyLong());
    }

    @Test
    @DisplayName("未查到发送消息：告警 NO_SEND_MESSAGE，仍 insert success")
    void receiveUserReply_noSendMessage() {
        when(messageMapper.selectOne(any())).thenReturn(null);
        doAnswer(invocation -> {
            SmsMessage m = invocation.getArgument(0, SmsMessage.class);
            m.setId(2L);
            return 1;
        }).when(messageMapper).insert(any(SmsMessage.class));

        assertThat(smsReplyService.receiveUserReply(okDto())).isEqualTo("success");

        verify(messageMapper).insert(any(SmsMessage.class));
        verify(sessionMapper, never()).update(any(), any());
        verify(rocketMQProducer, never()).syncSendDelaySecond(any(), any(), any(), anyLong());
        verify(alarmClient).sendAlarm(contains("[NO_SEND_MESSAGE]"), eq("短信引擎回调异常"),
                eq(AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode()));
    }

    @Test
    @DisplayName("发送消息存在但 sessionId 为空：告警 SEND_ROW_NO_SESSION_ID，insert，不更新会话、不发 MQ")
    void receiveUserReply_sendWithoutSession() {
        SmsMessage sendMsg = new SmsMessage();
        sendMsg.setSessionId(null);
        sendMsg.setPhone("13800138000");
        sendMsg.setRound(1);
        when(messageMapper.selectOne(any())).thenReturn(sendMsg);
        doAnswer(invocation -> {
            SmsMessage m = invocation.getArgument(0, SmsMessage.class);
            m.setId(3L);
            return 1;
        }).when(messageMapper).insert(any(SmsMessage.class));

        assertThat(smsReplyService.receiveUserReply(okDto())).isEqualTo("success");

        verify(sessionMapper, never()).update(any(), any());
        verify(rocketMQProducer, never()).syncSendDelaySecond(any(), any(), any(), anyLong());
        verify(alarmClient).sendAlarm(contains("[SEND_ROW_NO_SESSION_ID]"), eq("短信引擎回调异常"),
                eq(AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode()));
    }

    @Test
    @DisplayName("入参 null：不 insert，failure，告警 NULL_DTO")
    void receiveUserReply_nullDto() {
        assertThat(smsReplyService.receiveUserReply(null)).isEqualTo("failure");

        verify(messageMapper, never()).insert(any(SmsMessage.class));
        verify(alarmClient).sendAlarm(contains("[NULL_DTO]"), eq("短信引擎回调异常"),
                eq(AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode()));
    }

    @Test
    @DisplayName("缺 requestId 或 replyContent：failure，告警 MISSING_REQUIRED")
    void receiveUserReply_missingRequired() {
        UserReplyCallbackDTO dto = new UserReplyCallbackDTO();
        dto.setApiCode("3700001");

        assertThat(smsReplyService.receiveUserReply(dto)).isEqualTo("failure");

        verify(messageMapper, never()).insert(any(SmsMessage.class));
        verify(alarmClient).sendAlarm(argThat(c -> c.contains("[MISSING_REQUIRED]") && c.contains("3700001")),
                eq("短信引擎回调异常"), eq(AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode()));
    }

    @Test
    @DisplayName("replyTime 非法：告警 REPLY_TIME_PARSE，仍 success 并 insert")
    void receiveUserReply_invalidReplyTime_alarmsAndSuccess() {
        when(messageMapper.selectOne(any())).thenReturn(null);
        doAnswer(invocation -> {
            SmsMessage m = invocation.getArgument(0, SmsMessage.class);
            m.setId(4L);
            return 1;
        }).when(messageMapper).insert(any(SmsMessage.class));

        UserReplyCallbackDTO dto = new UserReplyCallbackDTO();
        dto.setRequestId("R1");
        dto.setReplyContent("x");
        dto.setReplyTime("not-a-date");

        assertThat(smsReplyService.receiveUserReply(dto)).isEqualTo("success");

        verify(messageMapper).insert(any(SmsMessage.class));
        verify(alarmClient).sendAlarm(argThat(c -> c.contains("[REPLY_TIME_PARSE]") && c.contains("not-a-date")),
                eq("短信引擎回调异常"), eq(AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode()));
        verify(alarmClient).sendAlarm(contains("[NO_SEND_MESSAGE]"), eq("短信引擎回调异常"),
                eq(AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode()));
    }
}

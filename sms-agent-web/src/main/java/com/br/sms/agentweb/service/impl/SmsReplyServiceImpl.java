package com.br.sms.agentweb.service.impl;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.constants.MqConstants;
import com.br.sms.agentcommon.dto.UserReplyMqPayload;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.common.enums.MessageTypeEnum;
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
import com.br.sms.agentcommon.util.AgentSilentWindowHelper;
import com.br.sms.agentcommon.util.JsonUtil;
import com.br.sms.agentcommon.util.SnowflakeIdGenerator;
import com.br.sms.agentweb.dto.UserReplyCallbackDTO;
import com.br.sms.agentweb.service.SmsReplyService;
import com.br.sms.agentweb.util.RocketMQProducer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * 用户回复服务实现。
 * <p><b>replyTime 解析失败</b>：打 {@code log.warn}，并调用 {@link AlarmApiClient} 记录场景 {@link #SCENE_REPLY_TIME_PARSE}，时间取 {@link LocalDateTime#now()}。</p>
 * <p>存在有效 {@code sessionId} 时：会话行不存在则无法更新；若状态为 {@link SessionStatusEnum#MANUAL_TERMINATE}，仅更新 {@code last_interaction_time}，不改状态、不发 MQ。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsReplyServiceImpl implements SmsReplyService {

    private static final DateTimeFormatter REPLY_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String ALARM_TITLE = "短信引擎回调异常";

    /** 告警正文统一前缀，便于钉钉检索 */
    private static final String ALARM_PREFIX = "[用户回复回调]";

    private static final String CALLBACK_SUCCESS = "success";
    private static final String CALLBACK_FAILURE = "failure";

    /** 场景：入参为空 */
    private static final String SCENE_NULL_DTO = "[NULL_DTO]";
    /** 场景：缺 requestId / replyContent */
    private static final String SCENE_MISSING_REQUIRED = "[MISSING_REQUIRED]";
    /** 场景：未查到发送消息（request_id + 发送类型） */
    private static final String SCENE_NO_SEND_MESSAGE = "[NO_SEND_MESSAGE]";
    /** 场景：发送消息存在但 session_id 为空 */
    private static final String SCENE_SEND_ROW_NO_SESSION_ID = "[SEND_ROW_NO_SESSION_ID]";
    /** 场景：replyTime 格式非法 */
    private static final String SCENE_REPLY_TIME_PARSE = "[REPLY_TIME_PARSE]";

    private final SmsSessionMapper sessionMapper;
    private final SmsMessageMapper messageMapper;
    private final SmsTaskMapper taskMapper;
    private final SmsStrategyMapper strategyMapper;
    private final SmsAgentConfigMapper agentConfigMapper;
    private final RocketMQProducer rocketMQProducer;
    private final AlarmApiClient alarmClient;
    private final SmsAgentDefaultConfigReader defaultConfigReader;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String receiveUserReply(UserReplyCallbackDTO dto) {
        long start = System.currentTimeMillis();
        if (dto == null) {
            log.warn("用户回复回调入参为空");
            alarmClient.sendAlarm(ALARM_PREFIX + SCENE_NULL_DTO + " 入参为 null（UserReplyCallbackDTO）",
                    ALARM_TITLE, AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
            return CALLBACK_FAILURE;
        }

        if (!StringUtils.hasText(dto.getRequestId()) || !StringUtils.hasText(dto.getReplyContent())) {
            String payload = dtoJsonForAlarm(dto);
            log.warn("用户回复回调必填字段缺失（需 requestId、replyContent），入参: {}", payload);
            alarmClient.sendAlarm(ALARM_PREFIX + SCENE_MISSING_REQUIRED
                            + " 缺少 requestId 或 replyContent。完整入参: " + payload,
                    ALARM_TITLE, AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
            return CALLBACK_FAILURE;
        }

        String payloadJson = dtoJsonForAlarm(dto);
        LocalDateTime receiveTime = parseReplyTime(dto.getReplyTime(), dto.getRequestId(), payloadJson);

        QueryWrapper<SmsMessage> sendWrap = new QueryWrapper<>();
        sendWrap.eq("request_id", dto.getRequestId())
                .eq("message_type", MessageTypeEnum.SEND.getCode())
                .orderByDesc("create_time")
                .last("LIMIT 1");
        SmsMessage sendMsg = messageMapper.selectOne(sendWrap);

        SmsMessage message = new SmsMessage();
        message.setRequestId(dto.getRequestId());
        message.setMessageType(MessageTypeEnum.RECEIVE.getCode());
        message.setContent(dto.getReplyContent());
        message.setReceiveTime(receiveTime);
        message.setReceiveResult(JsonUtil.toJson(dto));
        message.setApiCode(dto.getApiCode());

        if (sendMsg == null) {
            alarmClient.sendAlarm(ALARM_PREFIX + SCENE_NO_SEND_MESSAGE
                            + " 未查询到发送消息（request_id + 消息类型=发送，按 create_time 倒序取 1）。requestId="
                            + dto.getRequestId() + "。完整入参: " + payloadJson,
                    ALARM_TITLE, AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
            message.setReceiveStatus(0);
            messageMapper.insert(message);
            return CALLBACK_SUCCESS;
        }

        Long sessionId = sendMsg.getSessionId();
        message.setSessionId(sessionId);
        message.setRound(sendMsg.getRound());
        message.setPhone(sendMsg.getPhone());
        message.setTaskId(sendMsg.getTaskId());
        message.setApiCode(sendMsg.getApiCode());
        message.setReceiveStatus(0);
        messageMapper.insert(message);

        if (sessionId == null) {
            alarmClient.sendAlarm(ALARM_PREFIX + SCENE_SEND_ROW_NO_SESSION_ID
                            + " 发送消息记录存在但 session_id 为空，无法更新会话/发 MQ。requestId="
                            + dto.getRequestId() + "。完整入参: " + payloadJson,
                    ALARM_TITLE, AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
            return CALLBACK_SUCCESS;
        }

        SmsSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            log.warn("用户回复回调会话不存在，已落库接收消息，不更新会话、不发 MQ，sessionId: {}, requestId: {}",
                    sessionId, dto.getRequestId());
            return CALLBACK_SUCCESS;
        }
        if (SessionStatusEnum.MANUAL_TERMINATE.getCode().equals(session.getStatus())) {
            log.warn("会话已手动终止，仅更新最后交互时间，不发 MQ，sessionId: {}, requestId: {}",
                    sessionId, dto.getRequestId());
            UpdateWrapper<SmsSession> w = new UpdateWrapper<>();
            w.eq("id", sessionId).set("last_interaction_time", LocalDateTime.now());
            sessionMapper.update(null, w);
            return CALLBACK_SUCCESS;
        }

        UpdateWrapper<SmsSession> sessionUpdate = new UpdateWrapper<>();
        sessionUpdate.eq("id", sessionId)
                .set("status", SessionStatusEnum.INTERACTING.getCode())
                .set("last_interaction_time", LocalDateTime.now());
        sessionMapper.update(null, sessionUpdate);

        if (!defaultConfigReader.isAiReplyMqEnabled()) {
            log.warn("AI_REPLY_SWITCH 关闭，跳过用户回复延时 MQ，sessionId={}", sessionId);
            return CALLBACK_SUCCESS;
        }
        Long receiveMessageId = message.getId();
        if (receiveMessageId == null) {
            log.warn("接收消息插入后 id 为空，无法发 MQ，sessionId={}, requestId={}", sessionId, dto.getRequestId());
            return CALLBACK_SUCCESS;
        }
        long delaySec = resolveReplyDelaySeconds(session.getTaskId());
        UserReplyMqPayload mqPayload = new UserReplyMqPayload();
        mqPayload.setMessageId(receiveMessageId);
        mqPayload.setIdempotentKey(SnowflakeIdGenerator.getInstance().nextId());
        rocketMQProducer.syncSendDelaySecond(
                MqConstants.TOPIC_USER_REPLY,
                MqConstants.TAG_USER_REPLY,
                JSON.toJSONString(mqPayload),
                delaySec);

        log.warn("用户回复接口处理耗时，requestId: {}, 耗时: {}", dto.getRequestId(), (System.currentTimeMillis() - start) / 1000);
        return CALLBACK_SUCCESS;
    }

    /**
     * 用于告警与日志：DTO 序列化，失败时占位。
     */
    private static String dtoJsonForAlarm(UserReplyCallbackDTO dto) {
        String s = JsonUtil.toJson(dto);
        return s != null ? s : "(序列化失败)";
    }

    /**
     * 基础延时 + 可选静默（库内静默起止均非空才参与，否则仅用配置秒数）
     */
    private long resolveReplyDelaySeconds(Long taskId) {
        long baseSec = defaultConfigReader.getAiReplyGapSeconds();
        LocalDateTime now = LocalDateTime.now();
        if (taskId == null) {
            return baseSec;
        }
        SmsTask task = taskMapper.selectById(taskId);
        if (task == null || task.getStrategyId() == null) {
            return baseSec;
        }
        SmsStrategy strategy = strategyMapper.selectById(task.getStrategyId());
        if (strategy == null || strategy.getAgentConfigId() == null) {
            return baseSec;
        }
        SmsAgentConfig cfg = agentConfigMapper.selectById(strategy.getAgentConfigId());
        if (cfg == null) {
            return baseSec;
        }
        return AgentSilentWindowHelper.computeDelaySeconds(baseSec, cfg.getSlientStartTime(), cfg.getSlientEndTime(), now);
    }

    /**
     * 解析回复时间。空串或 null 使用当前时间；格式非法时打日志并告警（场景 {@link #SCENE_REPLY_TIME_PARSE}），再使用当前时间。
     */
    private LocalDateTime parseReplyTime(String replyTime, String requestId, String payloadJson) {
        if (replyTime == null || replyTime.isBlank()) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(replyTime.trim(), REPLY_TIME_FORMATTER);
        } catch (DateTimeParseException e) {
            log.warn("回复时间格式非法，使用当前时间，replyTime: {}", replyTime, e);
            alarmClient.sendAlarm(ALARM_PREFIX + SCENE_REPLY_TIME_PARSE
                            + " replyTime 无法按 yyyy-MM-dd HH:mm:ss 解析，已使用当前时间。requestId="
                            + requestId + "，replyTime=" + replyTime + "。完整入参: " + payloadJson,
                    ALARM_TITLE, AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
            return LocalDateTime.now();
        }
    }
}

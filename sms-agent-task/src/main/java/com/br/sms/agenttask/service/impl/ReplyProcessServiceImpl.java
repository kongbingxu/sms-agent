package com.br.sms.agenttask.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.common.enums.LlmInvokeStatusEnum;
import com.br.sms.agentcommon.common.enums.MessageTypeEnum;
import com.br.sms.agentcommon.util.JsonUtil;
import com.br.sms.agentcommon.util.PhoneUtil;
import com.br.sms.agenttask.provider.SmsEngineService;
import com.br.sms.agenttask.provider.LlmService;
import com.br.sms.agentcommon.llm.dto.DecisionLlmCallResult;
import com.br.sms.agentcommon.llm.dto.DecisionTemplateItem;
import com.br.sms.agentcommon.llm.dto.LlmDecisionRequest;
import com.br.sms.agentcommon.llm.DecisionLlmCaller;
import com.br.sms.agentcommon.llm.dto.LlmDecisionRequestBuilder;
import com.br.sms.agentcommon.llm.dto.LlmDecisionResponse;
import com.br.sms.agenttask.provider.dto.SmsSendRequest;
import com.br.sms.agenttask.provider.dto.SmsSendResponse;
import com.br.sms.agenttask.service.ReplyProcessService;
import com.br.sms.agentcommon.util.SnowflakeIdGenerator;
import com.alibaba.fastjson.JSON;
import com.br.sms.agentcommon.aop.MqIdempotent;
import com.br.sms.agentcommon.aop.Retryable;
import com.br.sms.agentcommon.aop.RetryableException;
import com.br.sms.agentcommon.dto.UserReplyMqPayload;
import com.br.sms.agentcommon.mq.MqIdempotentContext;
import com.br.sms.agentcommon.common.enums.SendStatusEnum;
import com.br.sms.agentcommon.common.enums.SessionStatusEnum;
import com.br.sms.agentcommon.common.enums.TaskStatusEnum;
import com.br.sms.agentcommon.dto.ChatMessageForLlm;
import com.br.sms.agentcommon.entity.*;
import com.br.sms.agentcommon.mapper.*;
import com.br.sms.agentcommon.redis.RedisLockService;
import com.br.sms.agentcommon.service.SessionMessageForLlmService;
import com.br.sms.agentcommon.util.TemplateVariableFiller;
import com.br.sms.agentcommon.util.ValidationFillResult;
import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 用户回复异步处理：校验会话/任务状态、LLM 决策、调用发送、写消息与更新会话
 * @author Generated
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReplyProcessServiceImpl implements ReplyProcessService {

    /**
     * 模板 Key 占位（无 keyName 时发送使用）
     */
    private static final String FALLBACK_TEMPLATE_KEY = "MOCK_REPLY_TEMPLATE";

    /** LLM 网关成功响应码，与 DecisionLlmCaller 等保持一致 */
    private static final String LLM_SUCCESS_RESPONSE_CODE = "000000";

    /** 用户回复聚合闸门：按会话 Redis 分布式锁，避免依赖库表行锁 */
    private static final String USER_REPLY_AGG_LOCK_PREFIX = "sms_agent:user_reply_agg:";
    private static final long USER_REPLY_AGG_LOCK_LEASE_MS = 60_000L;
    private static final long USER_REPLY_AGG_LOCK_WAIT_MS = 30_000L;

    private final SmsSessionMapper sessionMapper;
    private final SmsTaskMapper taskMapper;
    private final SmsStrategyMapper strategyMapper;
    private final SmsAgentConfigMapper agentConfigMapper;
    private final SmsAgentPromptRouteMapper promptRouteMapper;
    private final SmsTemplateTagBindingMapper templateTagBindingMapper;
    private final SmsTemplateMapper templateMapper;
    private final SmsMessageMapper messageMapper;
    private final SmsLlmLogMapper llmLogMapper;
    private final SmsCaseMapper caseMapper;
    private final SmsApiCodeConfigMapper apiCodeConfigMapper;
    private final SmsEngineService smsEngineService;
    private final LlmService llmService;
    private final AlarmApiClient alarmClient;
    private final SessionMessageForLlmService sessionMessageForLlmService;
    private final RedisLockService redisLockService;

    /**
     * 自注入，用于通过代理调用带 @Retryable 的方法以触发切面重试
     */
    @Autowired
    @Lazy
    private ReplyProcessServiceImpl self;

    /**
     * 用户回复流程统一上下文：贯穿 5 步，子方法内写失败原因或跳过标记并负责告警
     */
    private static class ReplyContext {
        boolean skip;
        String failReason;
        /**
         * DECISION 路由解析得到的 llmMerchantId，第一步校验通过后写入，第二步调用 LLM 前 set 到 request
         */
        String llmMerchantId;
        long sessionId;
        SmsSession session;
        SmsTask task;
        SmsStrategy strategy;
        SmsAgentConfig agentConfig;
        List<SmsTemplateTagBinding> bindings;
        Map<Long, SmsTemplate> engineTemplateIdToTemplate;
        SmsCase smsCase;
        DecisionLlmCallResult callResult;
        Long llmLogId;
        SmsTemplate selectedTemplate;
        String content;
        String llmThoughtJson;
        Map<String, Object> variables;
        Long selectedEngineTemplateId;
        Map<String, Object> llmVariables;
        SmsSendResponse sendResponse;
        String newRequestId;
        /** 聚合闸门确认的本批接收消息 id（0→1） */
        List<Long> aggregatedReceiveMessageIds;
        /** 本批上行拼接，供 DECISION user 侧 */
        String aggregatedUplinkText;
    }

    /**
     * 聚合闸门结果（会话存在性校验 + G1/G2；串行由 Redis 分布式锁保证）
     */
    private static final class AggregationGateOutcome {
        private final boolean proceed;
        private final List<Long> batchMessageIds;

        private AggregationGateOutcome(boolean proceed, List<Long> batchMessageIds) {
            this.proceed = proceed;
            this.batchMessageIds = batchMessageIds != null ? batchMessageIds : List.of();
        }

        static AggregationGateOutcome defer() {
            return new AggregationGateOutcome(false, List.of());
        }

        static AggregationGateOutcome ok(List<Long> ids) {
            return new AggregationGateOutcome(true, ids);
        }

        boolean isProceed() {
            return proceed;
        }

        List<Long> getBatchMessageIds() {
            return batchMessageIds;
        }
    }

    @Override
    @MqIdempotent
    public void process(String msgBody) {
        long start = System.currentTimeMillis();
        ReplyContext ctx = new ReplyContext();

        SmsMessage anchor = validateMqMessageBodyAndLoadAnchor(msgBody, start, ctx);
        if (anchor == null) {
            return;
        }
        MqIdempotentContext.setApiCode(anchor.getApiCode());
        long sessionId = anchor.getSessionId();
        LocalDateTime anchorCreateTime = anchor.getCreateTime() != null ? anchor.getCreateTime() : LocalDateTime.MIN;
        long anchorMessageId = anchor.getId();
        if (!runAggregationGateWithDistributedLock(sessionId, anchorCreateTime, anchorMessageId, start, ctx)) {
            return;
        }

        // 1. 校验会话/任务/策略/编排、候选模板、案件、DECISION 路由
        validateAndLoadContext(sessionId, ctx);

        // 2. 组装请求调用大模型并写 llm_log；3. 校验返参。校验不通过时由切面重试 2+1，每次重试都会重新调 LLM 并写 llm_log
        try {
            if (self != null) {
                self.callLlmAndValidateDecision(ctx);
            } else {
                callLlmAndValidateDecision(ctx);
            }
        } catch (RetryableException e) {
            String reason = e.getMessage() != null ? e.getMessage() : "决策校验重试耗尽";
            log.warn("决策校验重试耗尽，sessionId: {}, reason: {}", ctx.sessionId, reason);
            alarmClient.sendAlarm(String.format("决策校验重试耗尽，sessionId: %s, reason: %s", ctx.sessionId, reason),
                    "LLM决策校验异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            ctx.failReason = "决策校验不通过，重试耗尽";
        }

        // 4. 解密手机号、组装发送请求、调用短信引擎
        buildSendRequestAndCallEngine(ctx);

        // 5. 插入 sms_message、更新 sms_session
        saveMessageAndUpdateSession(ctx);

        log.warn("回复流程mq消费端耗时，sessionId: {}, 耗时: {}", ctx.sessionId, (System.currentTimeMillis() - start) / 1000);
    }

    /**
     * 解析 MQ 消息体为接收消息主键、加载行并校验类型与 session_id。
     * 失败时已打日志、告警及耗时；消息体非法时写入 {@code ctx.failReason}。
     *
     * @return 有效锚点消息；不可继续处理时返回 null
     */
    private SmsMessage validateMqMessageBodyAndLoadAnchor(String msgBody, long startMillis, ReplyContext ctx) {
        Long anchorMessageId = parseUserReplyMessageId(msgBody);
        if (anchorMessageId == null) {
            log.warn("用户回复 MQ 消息体缺少 messageId 或解析失败: {}", msgBody);
            alarmClient.sendAlarm("用户回复 MQ 消息体缺少 messageId 或解析失败: " + msgBody,
                    "用户回复校验异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            ctx.failReason = "消息体无效";
            log.warn("回复流程mq消费端耗时，messageId解析失败, 耗时: {}", (System.currentTimeMillis() - startMillis) / 1000);
            return null;
        }
        SmsMessage anchor = messageMapper.selectById(anchorMessageId);
        if (anchor == null || anchor.getSessionId() == null
                || !MessageTypeEnum.RECEIVE.getCode().equals(anchor.getMessageType())) {
            log.warn("锚点消息不存在或非接收类型或无 session_id，messageId={}", anchorMessageId);
            alarmClient.sendAlarm(String.format("用户回复锚点消息无效，messageId=%s", anchorMessageId),
                    "用户回复校验异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            log.warn("回复流程mq消费端耗时，锚点无效, 耗时: {}", (System.currentTimeMillis() - startMillis) / 1000);
            return null;
        }
        return anchor;
    }

    /**
     * 会话维度分布式锁内执行聚合闸门；成功则写入 {@code ctx} 上聚合结果。
     *
     * @return true 表示应继续后续 LLM/发送链路；false 表示已记录日志并应结束 {@link #process}
     */
    private boolean runAggregationGateWithDistributedLock(long sessionId, LocalDateTime anchorCreateTime,
                                                         long anchorMessageId, long startMillis, ReplyContext ctx) {
        String aggLockKey = USER_REPLY_AGG_LOCK_PREFIX + sessionId;
        String aggLockToken = UUID.randomUUID().toString();
        try {
            if (!redisLockService.tryLockWithWait(aggLockKey, aggLockToken, USER_REPLY_AGG_LOCK_LEASE_MS, USER_REPLY_AGG_LOCK_WAIT_MS)) {
                log.warn("用户回复聚合获取分布式锁超时，defer，sessionId={}, anchorMessageId={}", sessionId, anchorMessageId);
                log.warn("回复流程mq消费端耗时，sessionId: {}, 耗时: {}", sessionId, (System.currentTimeMillis() - startMillis) / 1000);
                return false;
            }
            AggregationGateOutcome gateOutcome = runAggregationGateViaProxy(sessionId, anchorCreateTime);
            if (!gateOutcome.isProceed()) {
                log.warn("用户回复聚合闸门结束（存在更晚上行或无待聚合行），sessionId={}, anchorMessageId={}",
                        sessionId, anchorMessageId);
                log.warn("回复流程mq消费端耗时，sessionId: {}, 耗时: {}", sessionId, (System.currentTimeMillis() - startMillis) / 1000);
                return false;
            }
            ctx.aggregatedReceiveMessageIds = gateOutcome.getBatchMessageIds();
            ctx.aggregatedUplinkText = buildAggregatedUplinkText(sessionId, ctx.aggregatedReceiveMessageIds);
            return true;
        } finally {
            redisLockService.unlock(aggLockKey, aggLockToken);
        }
    }

    /**
     * 经 Spring 代理调用 {@link #runAggregationGate}，保证方法上的 {@link Transactional} 生效；
     * {@code self} 为空时（如部分单测未注入）退化为同类直连。
     */
    private AggregationGateOutcome runAggregationGateViaProxy(long sessionId, LocalDateTime anchorCreateTime) {
        return self != null ? self.runAggregationGate(sessionId, anchorCreateTime) : runAggregationGate(sessionId, anchorCreateTime);
    }

    /**
     * 解析锚点接收消息 id：支持 JSON（{@link UserReplyMqPayload}）或历史纯数字串。
     */
    private static Long parseUserReplyMessageId(String msgBody) {
        if (msgBody == null || msgBody.isBlank()) {
            return null;
        }
        String trim = msgBody.trim();
        if (trim.startsWith("{")) {
            try {
                UserReplyMqPayload p = JSON.parseObject(trim, UserReplyMqPayload.class);
                return p != null ? p.getMessageId() : null;
            } catch (Exception e) {
                return null;
            }
        }
        try {
            return Long.parseLong(trim);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * G1（存在更晚上行则放弃）+ G2（receive_status=0 或 NULL 批量置 1）。并发串行由调用方 Redis 锁保证。
     */
    @Transactional(rollbackFor = Exception.class)
    public AggregationGateOutcome runAggregationGate(long sessionId, LocalDateTime anchorCreateTime) {
        SmsSession existing = sessionMapper.selectById(sessionId);
        if (existing == null) {
            return AggregationGateOutcome.defer();
        }
        LambdaQueryWrapper<SmsMessage> newerWrap = new LambdaQueryWrapper<SmsMessage>()
                .eq(SmsMessage::getSessionId, sessionId)
                .eq(SmsMessage::getMessageType, MessageTypeEnum.RECEIVE.getCode())
                .eq(SmsMessage::getIsDelete, 0)
                .gt(SmsMessage::getCreateTime, anchorCreateTime);
        Long newerCnt = messageMapper.selectCount(newerWrap);
        if (newerCnt != null && newerCnt > 0) {
            return AggregationGateOutcome.defer();
        }
        LambdaQueryWrapper<SmsMessage> batchWrap = new LambdaQueryWrapper<SmsMessage>()
                .eq(SmsMessage::getSessionId, sessionId)
                .eq(SmsMessage::getMessageType, MessageTypeEnum.RECEIVE.getCode())
                .eq(SmsMessage::getIsDelete, 0)
                .and(w -> w.eq(SmsMessage::getReceiveStatus, 0).or().isNull(SmsMessage::getReceiveStatus));
        List<SmsMessage> batch = messageMapper.selectList(batchWrap);
        if (batch == null || batch.isEmpty()) {
            return AggregationGateOutcome.defer();
        }
        List<Long> ids = batch.stream().map(SmsMessage::getId).filter(Objects::nonNull).collect(Collectors.toList());
        if (ids.isEmpty()) {
            return AggregationGateOutcome.defer();
        }
        UpdateWrapper<SmsMessage> uw = new UpdateWrapper<>();
        uw.in("id", ids).set("receive_status", 1);
        messageMapper.update(null, uw);
        return AggregationGateOutcome.ok(ids);
    }

    private String buildAggregatedUplinkText(long sessionId, List<Long> aggregatedIds) {
        if (aggregatedIds == null || aggregatedIds.isEmpty()) {
            return getLastReceiveContent(sessionId);
        }
        LambdaQueryWrapper<SmsMessage> w = new LambdaQueryWrapper<SmsMessage>()
                .in(SmsMessage::getId, aggregatedIds)
                .eq(SmsMessage::getMessageType, MessageTypeEnum.RECEIVE.getCode())
                .orderByAsc(SmsMessage::getCreateTime);
        List<SmsMessage> rows = messageMapper.selectList(w);
        if (rows == null || rows.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (SmsMessage m : rows) {
            if (m.getContent() != null && !m.getContent().isBlank()) {
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append(m.getContent().trim());
            }
        }
        return sb.length() > 0 ? sb.toString() : getLastReceiveContent(sessionId);
    }

    /**
     * 1. 校验：会话/任务/策略/编排存在且可处理，查询候选模板与案件，并校验 DECISION 路由已配置。
     * 异常分支打日志并告警并设置 ctx.failReason；会话已手动终止/任务已完成/已过截止时间仅打日志并设置 ctx.skip。
     */
    private void validateAndLoadContext(long sessionId, ReplyContext ctx) {
        SmsSession session = sessionMapper.selectById(sessionId);
        if (session == null) {
            log.warn("会话不存在，sessionId: {}", sessionId);
            String errorMsg = String.format("会话不存在，sessionId: %s", sessionId);
            alarmClient.sendAlarm(errorMsg, "用户回复校验异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            ctx.failReason = "会话不存在";
            return;
        }
        if (SessionStatusEnum.MANUAL_TERMINATE.getCode().equals(session.getStatus())) {
            log.warn("会话已手动终止，不处理，sessionId: {}", sessionId);
            ctx.skip = true;
            return;
        }
        SmsTask task = taskMapper.selectById(session.getTaskId());
        if (task == null) {
            log.warn("任务不存在，taskId: {}", session.getTaskId());
            String errorMsg = String.format("任务不存在，taskId: %s", session.getTaskId());
            alarmClient.sendAlarm(errorMsg, "用户回复校验异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            ctx.failReason = "任务不存在";
            return;
        }
        if (TaskStatusEnum.COMPLETED.getCode().equals(task.getStatus()) ||
                TaskStatusEnum.SUMMARY_DONE.getCode().equals(task.getStatus())) {
            log.warn("任务已完成，不处理，taskId: {}", task.getId());
            ctx.skip = true;
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        if (task.getEndTime() != null && now.isAfter(task.getEndTime())) {
            log.warn("任务已过截止时间，不处理，taskId: {}, endTime: {}", task.getId(), task.getEndTime());
            ctx.skip = true;
            return;
        }
        SmsStrategy strategy = strategyMapper.selectById(task.getStrategyId());
        if (strategy == null) {
            log.warn("策略不存在，strategyId: {}", task.getStrategyId());
            String errorMsg = String.format("策略不存在，strategyId: %s", task.getStrategyId());
            alarmClient.sendAlarm(errorMsg, "用户回复校验异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            ctx.failReason = "策略不存在";
            return;
        }
        SmsAgentConfig agentConfig = agentConfigMapper.selectById(strategy.getAgentConfigId());
        if (agentConfig == null) {
            log.warn("Agent 配置不存在，agentConfigId: {}", strategy.getAgentConfigId());
            String errorMsg = String.format("Agent 配置不存在，agentConfigId: %s", strategy.getAgentConfigId());
            alarmClient.sendAlarm(errorMsg, "用户回复校验异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            ctx.failReason = "Agent 配置不存在";
            return;
        }
        LambdaQueryWrapper<SmsTemplateTagBinding> bindingWrapper = new LambdaQueryWrapper<>();
        bindingWrapper.eq(SmsTemplateTagBinding::getAgentConfigId, agentConfig.getId())
                .eq(SmsTemplateTagBinding::getIsDelete, 0);
        List<SmsTemplateTagBinding> bindings = templateTagBindingMapper.selectList(bindingWrapper);

        Map<Long, SmsTemplate> engineTemplateIdToTemplate = new HashMap<>();
        String apiCode = strategy.getApiCode();
        for (SmsTemplateTagBinding binding : bindings) {
            if (binding.getEngineTemplateId() == null) {
                continue;
            }
            SmsTemplate template = templateMapper.selectByApiCodeAndEngineTemplateId(apiCode, binding.getEngineTemplateId());
            if (template != null && template.getEngineTemplateId() != null) {
                engineTemplateIdToTemplate.put(template.getEngineTemplateId(), template);
            }
        }
        if (engineTemplateIdToTemplate.isEmpty()) {
            log.warn("无候选模板（templateList/available_strategies 为空），拒绝调用 LLM，sessionId: {}", sessionId);
            String errorMsg = String.format("无候选模板，sessionId: %s，请配置编排模板后再试", sessionId);
            alarmClient.sendAlarm(errorMsg, "用户回复校验异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            ctx.failReason = "无候选模板，请配置编排模板后再试";
            return;
        }

        SmsCase smsCase = caseMapper.selectById(session.getCaseId());
        if (smsCase == null) {
            log.warn("案件不存在，caseId: {}", session.getCaseId());
            String errorMsg = String.format("案件不存在，caseId: %s", session.getCaseId());
            alarmClient.sendAlarm(errorMsg, "用户回复校验异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            ctx.failReason = "案件不存在";
            return;
        }

        String llmMerchantId = llmService.getLlmMerchantIdForDecision(agentConfig.getId());
        if (llmMerchantId == null || llmMerchantId.isBlank()) {
            log.warn("LLM 决策未配置路由或模型，agentConfigId={}", agentConfig.getId());
            String errorMsg = String.format("LLM 决策未配置路由或模型，agentConfigId=%s，请配置 DECISION 路由后再试", agentConfig.getId());
            alarmClient.sendAlarm(errorMsg, "用户回复校验异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            ctx.failReason = "未配置 DECISION 路由";
            return;
        }

        ctx.sessionId = sessionId;
        ctx.llmMerchantId = llmMerchantId;
        ctx.session = session;
        ctx.task = task;
        ctx.strategy = strategy;
        ctx.agentConfig = agentConfig;
        ctx.bindings = bindings;
        ctx.engineTemplateIdToTemplate = engineTemplateIdToTemplate;
        ctx.smsCase = smsCase;
    }

    /**
     * 2+3 合并：组装请求调用大模型并写 llm_log，再校验返参。
     * 校验不通过时打日志、告警并抛出 {@link RetryableException}，由切面按默认次数重试；每次重试都会重新调 LLM 并写 llm_log。
     */
    @Retryable
    public void callLlmAndValidateDecision(ReplyContext ctx) {
        callLlmAndWriteLog(ctx);
        if (ctx.skip || ctx.failReason != null) {
            return;
        }
        validateDecisionResponse(ctx);
        if (ctx.failReason != null) {
            String reason = ctx.failReason;
            ctx.failReason = null;
            throw new RetryableException("决策校验不通过: " + reason);
        }
    }

    /**
     * 2. 组装 DECISION 请求、调用大模型、写 sms_llm_log。
     * 若 LLM 未返回决策（decision==null），设置 ctx.skip 表示本流程不发短信但算成功结束。
     */
    private void callLlmAndWriteLog(ReplyContext ctx) {
        if (ctx.skip || ctx.failReason != null) {
            return;
        }
        LlmDecisionRequest request = buildDecisionRequest(ctx.sessionId, ctx.agentConfig, ctx.bindings, ctx.smsCase,
                ctx.aggregatedUplinkText);
        request.setLlmMerchantId(ctx.llmMerchantId);
        DecisionLlmCallResult callResult = llmService.decision(request);
        String receiveIdsCsv = (ctx.aggregatedReceiveMessageIds == null || ctx.aggregatedReceiveMessageIds.isEmpty())
                ? null
                : ctx.aggregatedReceiveMessageIds.stream().map(String::valueOf).collect(Collectors.joining(","));
        Long llmLogId = writeLlmLog(ctx.session, ctx.task, ctx.strategy, ctx.agentConfig.getId(), request, callResult,
                receiveIdsCsv);

        LlmDecisionResponse decision = callResult.getDecision();
        if (decision == null) {
            log.warn("LLM 未返回决策，不发送短信，sessionId: {}, llm_log id: {}", ctx.sessionId, llmLogId);
            String errorMsg = String.format("LLM 未返回决策，sessionId: %s, llm_log id: %s，请排查大模型返回或解析", ctx.sessionId, llmLogId);
            alarmClient.sendAlarm(errorMsg, "LLM决策返回异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            ctx.skip = true;
            return;
        }

        ctx.callResult = callResult;
        ctx.llmLogId = llmLogId;
    }

    /**
     * 3. 校验大模型返参（模板 id、候选集、变量与填充等），与调试沙箱共用 TemplateVariableFiller.validateDecisionAndFill。
     * 不通过则打日志、告警并设置 ctx.failReason；通过则设置 ctx 上发短信与落库所需字段。
     */
    private void validateDecisionResponse(ReplyContext ctx) {
        if (ctx.skip || ctx.failReason != null) {
            return;
        }
        LlmDecisionResponse decision = ctx.callResult.getDecision();
        if (decision == null) {
            return;
        }
        Long selectedEngineTemplateId = decision.getSelectedTemplateId();
        Map<String, Object> llmVariables = decision.getVariables() != null ? decision.getVariables() : new HashMap<>();
        Map<String, Object> variables = mergeCaseAndLlmVariablesForFill(ctx.smsCase.getVariables(), llmVariables);
        String thought = decision.getThought() != null ? decision.getThought() : "";
        Double confidence = decision.getConfidence() != null ? decision.getConfidence() : 0.9;

        Map<Long, String> idToBody = new HashMap<>();
        for (Map.Entry<Long, SmsTemplate> e : ctx.engineTemplateIdToTemplate.entrySet()) {
            if (e.getValue().getBody() != null) {
                idToBody.put(e.getKey(), e.getValue().getBody());
            }
        }
        ValidationFillResult fillResult = TemplateVariableFiller.validateDecisionAndFill(selectedEngineTemplateId, idToBody, variables);
        if (!fillResult.isSuccess()) {
            String failReason = fillResult.getFailReason();
            log.warn("大模型返参校验不通过，流程终止，sessionId: {}, reason: {}, llm_log id: {}",
                    ctx.sessionId, failReason, ctx.llmLogId);
            String errorMsg = String.format("大模型返参校验不通过，sessionId: %s, llm_log id: %s, reason: %s", ctx.sessionId, ctx.llmLogId, failReason);
            alarmClient.sendAlarm(errorMsg, "LLM决策校验异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            ctx.failReason = "校验不通过，流程终止：" + failReason;
            return;
        }
        SmsTemplate selectedTemplate = ctx.engineTemplateIdToTemplate.get(selectedEngineTemplateId);
        String content = fillResult.getFilledContent();
        if (selectedTemplate == null || content == null) {
            log.warn("内部错误：校验通过但模板或内容为空，sessionId: {}, llm_log id: {}", ctx.sessionId, ctx.llmLogId);
            String errorMsg = String.format("内部错误：校验通过但模板或内容为空，sessionId: %s, llm_log id: %s", ctx.sessionId, ctx.llmLogId);
            alarmClient.sendAlarm(errorMsg, "LLM决策校验异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            ctx.failReason = "内部错误：校验通过但模板或内容为空";
            return;
        }

        ctx.selectedTemplate = selectedTemplate;
        ctx.content = content;
        ctx.llmThoughtJson = buildLlmThoughtJson(thought, selectedEngineTemplateId, variables, confidence);
        ctx.variables = variables;
        ctx.selectedEngineTemplateId = selectedEngineTemplateId;
        ctx.llmVariables = llmVariables;
    }

    /**
     * 4. 组装发送请求、校验解密手机号、调用短信引擎发送。
     * 失败时打日志并告警并设置 ctx.failReason。
     */
    private void buildSendRequestAndCallEngine(ReplyContext ctx) {
        if (ctx.skip || ctx.failReason != null) {
            return;
        }
        SmsCase smsCase = ctx.smsCase;
        long sessionId = ctx.sessionId;
        SmsTemplate selectedTemplate = ctx.selectedTemplate;
        String content = ctx.content;
        Map<String, Object> variables = ctx.variables;
        Long selectedEngineTemplateId = ctx.selectedEngineTemplateId;

        String decryptedPhone = PhoneUtil.getDecryptedPhone(smsCase.getPhone(), smsCase.getEncrypt());
        if (decryptedPhone == null || decryptedPhone.isBlank()) {
            String errorMsg = String.format("GRPC服务解密失败，解密手机号为空，禁止调用短信引擎，sessionId: %s, caseId: %s", sessionId, smsCase.getId());
            log.warn("{}", errorMsg);
            alarmClient.sendAlarm(errorMsg, "短信引擎发送异常", AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
            ctx.failReason = "解密手机号为空，无法发送";
            return;
        }

        SmsApiCodeConfig apiCodeConfig = getApiCodeConfig(smsCase.getApiCode());
        int compId = parseCompId(apiCodeConfig);
        String newRequestId = generateRequestId();

        SmsSendRequest sendRequest = new SmsSendRequest();
        sendRequest.setRequestId(newRequestId);
        sendRequest.setApiCode(smsCase.getApiCode());
        sendRequest.setCompId(compId);
        sendRequest.setPhone(decryptedPhone);
        sendRequest.setTemplateKey(selectedTemplate.getKeyName() != null ? selectedTemplate.getKeyName() : FALLBACK_TEMPLATE_KEY);
        sendRequest.setTemplateId(selectedEngineTemplateId);
        sendRequest.setContent(content);
        sendRequest.setVariables(variables);
        sendRequest.setAreaProvince(smsCase.getProvince() != null ? smsCase.getProvince() : "unknown");
        sendRequest.setAreaCity(smsCase.getRegLocation() != null ? smsCase.getRegLocation() : "unknown");
        sendRequest.setTelOperatorType(smsCase.getTelOpt() != null ? smsCase.getTelOpt() : 0);

        LambdaQueryWrapper<SmsMessage> sendOnlyWrapper = new LambdaQueryWrapper<>();
        sendOnlyWrapper.eq(SmsMessage::getSessionId, sessionId).eq(SmsMessage::getMessageType, MessageTypeEnum.SEND.getCode());
        List<SmsMessage> sendMessages = messageMapper.selectList(sendOnlyWrapper);
        long distinctRequestIdCount = sendMessages.stream()
                .map(SmsMessage::getRequestId)
                .filter(Objects::nonNull)
                .distinct()
                .count();
        int newRound = (int) distinctRequestIdCount + 1;

        SmsSession session = ctx.session;
        SmsMessage sendMessage = new SmsMessage();
        sendMessage.setApiCode(session.getApiCode());
        sendMessage.setPhone(session.getPhone());
        sendMessage.setTaskId(session.getTaskId());
        sendMessage.setSessionId(sessionId);
        sendMessage.setRequestId(newRequestId);
        sendMessage.setRound(newRound);
        sendMessage.setMessageType(MessageTypeEnum.SEND.getCode());
        sendMessage.setContent(content);
        sendMessage.setEngineTemplateId(selectedEngineTemplateId);
        sendMessage.setLlmThought(ctx.llmThoughtJson);
        sendMessage.setSendStatus(SendStatusEnum.PENDING_SEND.getCode());
        sendMessage.setSendResult(null);
        sendMessage.setSendTime(null);
        messageMapper.insert(sendMessage);

        SmsSendResponse sendResponse;
        try {
            sendResponse = smsEngineService.sendSms(sendRequest);
        } catch (RetryableException e) {
            String retryMsg = String.format("短信引擎发送重试耗尽仍失败，sessionId: %s", sessionId);
            log.warn("{}", retryMsg + " " + e.getMessage());
            alarmClient.sendAlarm(retryMsg + " " + e.getMessage(), "短信引擎发送异常", AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
            updateMessageSendResult(sendMessage.getId(), SendStatusEnum.SEND_FAILED.getCode(), null, LocalDateTime.now());
            ctx.failReason = "短信引擎发送失败";
            return;
        }
        if (sendResponse == null || !Boolean.TRUE.equals(sendResponse.getSuccess())) {
            String errorMsg = String.format("短信引擎发送失败，sessionId: %s, error: %s", sessionId, sendResponse != null ? sendResponse.getErrorMessage() :
                    "null response");
            log.warn("{}", errorMsg);
            alarmClient.sendAlarm(errorMsg, "短信引擎发送异常", AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
            updateMessageSendResult(sendMessage.getId(), SendStatusEnum.SEND_FAILED.getCode(),
                    sendResponse != null ? sendResponse.getSendResult() : null, LocalDateTime.now());
            ctx.failReason = "短信引擎发送失败";
            return;
        }

        updateMessageSendResult(sendMessage.getId(), SendStatusEnum.SEND_SUCCESS.getCode(), sendResponse.getSendResult(), LocalDateTime.now());
        ctx.sendResponse = sendResponse;
        ctx.newRequestId = newRequestId;
    }

    private void updateMessageSendResult(Long messageId, int sendStatus, String sendResult, LocalDateTime sendTime) {
        if (messageId == null) {
            return;
        }
        UpdateWrapper<SmsMessage> update = new UpdateWrapper<>();
        update.eq("id", messageId)
                .set("send_status", sendStatus)
                .set("send_result", sendResult)
                .set("send_time", sendTime);
        messageMapper.update(null, update);
    }

    /**
     * 5. 更新 sms_session（last_request_id、last_interaction_time、status、extract）。
     * sms_message 已在步骤 4 先落库再调引擎并更新发送结果。
     */
    private void saveMessageAndUpdateSession(ReplyContext ctx) {
        if (ctx.skip || ctx.failReason != null) {
            return;
        }
        long sessionId = ctx.sessionId;
        SmsSession session = ctx.session;
        SmsCase smsCase = ctx.smsCase;
        Map<String, Object> llmVariables = ctx.llmVariables;
        String newRequestId = ctx.newRequestId;

        Map<String, Object> mergedExtract = mergeExtractExcludingCaseKeys(session.getExtract(), smsCase.getVariables(), llmVariables);
        String extractJson = JsonUtil.toJson(mergedExtract);

        UpdateWrapper<SmsSession> sessionUpdate = new UpdateWrapper<>();
        sessionUpdate.eq("id", sessionId)
                .set("last_request_id", newRequestId)
                .set("last_interaction_time", LocalDateTime.now())
                .set("status", SessionStatusEnum.PENDING_REPLY.getCode())
                .set("extract", extractJson);
        sessionMapper.update(null, sessionUpdate);
    }

    /**
     * 组装 DECISION 请求（与沙箱共用 LlmDecisionRequestBuilder）。user_profile 取自 case.variables；
     * call_summary 取自 case.call_summary（可空，不影响 LLM）；chat_history 带 timestamp。
     */
    private LlmDecisionRequest buildDecisionRequest(long sessionId, SmsAgentConfig agentConfig,
                                                    List<SmsTemplateTagBinding> bindings, SmsCase smsCase,
                                                    String aggregatedUplinkText) {
        Map<String, Object> userProfile = new HashMap<>();
        if (smsCase.getVariables() != null && !smsCase.getVariables().isBlank()) {
            Map<String, Object> parsed = JsonUtil.fromJson(smsCase.getVariables(), new TypeReference<Map<String, Object>>() {
            });
            if (parsed != null) {
                userProfile.putAll(parsed);
            }
        }
        List<ChatMessageForLlm> chatHistory = sessionMessageForLlmService.listMessagesForLlm(sessionId,
                Set.of(MessageTypeEnum.SEND.getCode(), MessageTypeEnum.RECEIVE.getCode()));
        SmsStrategy strategy = strategyMapper.selectOne(
                new LambdaQueryWrapper<SmsStrategy>().eq(SmsStrategy::getAgentConfigId, agentConfig.getId()).last("LIMIT 1"));
        String apiCode = strategy != null ? strategy.getApiCode() : null;
        List<DecisionTemplateItem> availableTemplates = new ArrayList<>();
        for (SmsTemplateTagBinding binding : bindings) {
            if (binding.getEngineTemplateId() == null) {
                continue;
            }
            SmsTemplate t = apiCode != null ? templateMapper.selectByApiCodeAndEngineTemplateId(apiCode, binding.getEngineTemplateId()) : null;
            if (t == null || t.getEngineTemplateId() == null) {
                continue;
            }
            DecisionTemplateItem item = new DecisionTemplateItem();
            item.setId(t.getEngineTemplateId());
            item.setLabel(t.getKeyName());
            item.setContent(t.getBody());
            item.setVariables(new ArrayList<>(TemplateVariableFiller.extractVariableNames(t.getBody() != null ? t.getBody() : "")));
            availableTemplates.add(item);
        }
        String lastReplyContent = aggregatedUplinkText != null && !aggregatedUplinkText.isBlank()
                ? aggregatedUplinkText
                : getLastReceiveContent(sessionId);
        LlmDecisionRequest request = LlmDecisionRequestBuilder.build(
                agentConfig.getBusinessRulePrompt(), userProfile, chatHistory, availableTemplates,
                lastReplyContent != null ? lastReplyContent : "", null, agentConfig.getId(),
                smsCase.getCallSummary());
        return request;
    }

    /**
     * 取本会话最近一条接收消息（用户回复）内容。
     */
    private String getLastReceiveContent(long sessionId) {
        LambdaQueryWrapper<SmsMessage> w = new LambdaQueryWrapper<SmsMessage>()
                .eq(SmsMessage::getSessionId, sessionId)
                .eq(SmsMessage::getMessageType, MessageTypeEnum.RECEIVE.getCode())
                .orderByDesc(SmsMessage::getId)
                .last("LIMIT 1");
        SmsMessage msg = messageMapper.selectOne(w);
        return msg != null ? msg.getContent() : null;
    }

    /**
     * 模板填充用变量合并：案件上传变量优先，LLM 只补非上传 key（与沙箱共用 TemplateVariableFiller.mergeVariablesForFill）。
     */
    private Map<String, Object> mergeCaseAndLlmVariablesForFill(String caseVariablesJson, Map<String, Object> llmVariables) {
        return TemplateVariableFiller.mergeVariablesForFill(caseVariablesJson, llmVariables);
    }

    /**
     * 写回 session.extract：以当前 extract 为底，仅将 LLM 返回的 variables 中 key 不在 case.variables 中的写入；
     * 不删除 extract 中已有且本次未返回的 key。
     */
    private Map<String, Object> mergeExtractExcludingCaseKeys(String extractJson, String caseVariablesJson, Map<String, Object> llmVariables) {
        Map<String, Object> merged = new HashMap<>();
        if (extractJson != null && !extractJson.isBlank()) {
            Map<String, Object> parsed = JsonUtil.fromJson(extractJson, new TypeReference<Map<String, Object>>() {
            });
            if (parsed != null) {
                merged.putAll(parsed);
            }
        }
        Set<String> caseKeys = new HashSet<>();
        if (caseVariablesJson != null && !caseVariablesJson.isBlank()) {
            Map<String, Object> caseVars = JsonUtil.fromJson(caseVariablesJson, new TypeReference<Map<String, Object>>() {
            });
            if (caseVars != null) {
                caseKeys.addAll(caseVars.keySet());
            }
        }
        if (llmVariables != null) {
            for (Map.Entry<String, Object> e : llmVariables.entrySet()) {
                if (!caseKeys.contains(e.getKey())) {
                    merged.put(e.getKey(), e.getValue());
                }
            }
        }
        return merged;
    }

    /**
     * 构造 llm_thought JSON：thought、selected_template、variables、confidence。
     */
    private String buildLlmThoughtJson(String thought, Long selectedTemplate, Map<String, Object> variables,
                                       Double confidence) {
        Map<String, Object> map = new HashMap<>();
        map.put("thought", thought);
        map.put("selected_template", selectedTemplate);
        map.put("variables", variables != null ? variables : Collections.emptyMap());
        map.put("confidence", confidence);
        return JsonUtil.toJson(map);
    }

    /**
     * 写入 LLM 调用日志（成功与失败均写，含 systemPrompt/userPrompt/时间/is_delete/error_message）。
     * @return 插入的 sms_llm_log 主键 id，便于校验失败时告警带上 log id
     */
    private Long writeLlmLog(SmsSession session, SmsTask task, SmsStrategy strategy,
                             Long agentConfigId, LlmDecisionRequest request, DecisionLlmCallResult callResult,
                             String receiveMessageIdsCsv) {
        SmsAgentPromptRoute route = promptRouteMapper.selectOne(
                new LambdaQueryWrapper<SmsAgentPromptRoute>()
                        .eq(SmsAgentPromptRoute::getAgentConfigId, agentConfigId)
                        .eq(SmsAgentPromptRoute::getPromptType, "DECISION")
                        .eq(SmsAgentPromptRoute::getIsDelete, 0));
        SmsLlmLog logEntity = new SmsLlmLog();
        logEntity.setApiCode(session.getApiCode());
        logEntity.setPhone(session.getPhone());
        logEntity.setCaseNo(session.getCaseNo());
        logEntity.setStrategyId(strategy.getId());
        logEntity.setTaskId(task.getId());
        logEntity.setAgentConfigId(agentConfigId);
        logEntity.setReceiveMessageIds(receiveMessageIdsCsv);
        logEntity.setSessionId(session.getId());
        logEntity.setPromptType("DECISION");
        logEntity.setRouteMode(route != null ? route.getRouteMode() : null);
        logEntity.setLlmMerchantName(route != null ? route.getLlmMerchantName() : null);
        logEntity.setLlmRequest(callResult.getRawLlmRequestJson());
        logEntity.setLlmResponse(callResult.getRawLlmResponseJson());
        String systemPrompt = buildDecisionSystemPromptForLog(request);
        logEntity.setSystemPrompt(systemPrompt);
        logEntity.setUserPrompt(request.getUserContent() != null ? request.getUserContent() : "");
        LlmDecisionResponse decision = callResult.getDecision();
        if (decision != null) {
            logEntity.setSelectedTemplateId(decision.getSelectedTemplateId());
            logEntity.setStatus(LlmInvokeStatusEnum.SUCCESS.getCode());
        } else {
            logEntity.setSelectedTemplateId(null);
            logEntity.setStatus(LlmInvokeStatusEnum.FAIL.getCode());
        }
        if ((callResult.getResponseCode() != null)
                && (!LLM_SUCCESS_RESPONSE_CODE.equals(callResult.getResponseCode()))) {
            logEntity.setStatus(LlmInvokeStatusEnum.FAIL.getCode());
            logEntity.setErrorMessage(
                    (callResult.getResponseMessage() != null)
                            ? callResult.getResponseMessage()
                            : ("code=" + callResult.getResponseCode()));
        } else if ((decision == null) && (callResult.getResponseMessage() != null)) {
            logEntity.setErrorMessage(callResult.getResponseMessage());
        }
        LocalDateTime now = LocalDateTime.now();
        logEntity.setCreateTime(now);
        logEntity.setUpdateTime(now);
        logEntity.setIsDelete(0);
        llmLogMapper.insert(logEntity);
        return logEntity.getId();
    }

    /**
     * 与 {@link DecisionLlmCaller} 下发 LLM 的 system 结构一致，用于写 log 的 systemPrompt
     */
    private static String buildDecisionSystemPromptForLog(LlmDecisionRequest request) {
        String json = JsonUtil.toJson(DecisionLlmCaller.buildDecisionSystemContentMap(request));
        return json != null ? json : "{}";
    }

    private SmsApiCodeConfig getApiCodeConfig(String apiCode) {
        if (apiCode == null) {
            return null;
        }
        LambdaQueryWrapper<SmsApiCodeConfig> w = new LambdaQueryWrapper<>();
        w.eq(SmsApiCodeConfig::getApiCode, apiCode);
        return apiCodeConfigMapper.selectOne(w);
    }

    private int parseCompId(SmsApiCodeConfig config) {
        if (config == null || config.getCid() == null || config.getCid().isBlank()) {
            return 0;
        }
        try {
            return Integer.parseInt(config.getCid().trim());
        } catch (NumberFormatException e) {
            log.warn("cid 解析失败，apiCode: {}, cid: {}", config.getApiCode(), config.getCid());
            return 0;
        }
    }

    private String generateRequestId() {
        return SnowflakeIdGenerator.getInstance().nextIdStr();
    }
}

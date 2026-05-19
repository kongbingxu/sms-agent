package com.br.sms.agentcommon.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.common.enums.MessageTypeEnum;
import com.br.sms.agentcommon.common.enums.LlmInvokeStatusEnum;
import com.br.sms.agentcommon.common.enums.TaskStatusEnum;
import com.br.sms.agentcommon.common.enums.SendStatusEnum;
import com.br.sms.agentcommon.aop.RetryableException;
import com.br.sms.agentcommon.entity.SmsCase;
import com.br.sms.agentcommon.entity.SmsLlmLog;
import com.br.sms.agentcommon.dto.ChatMessageForLlm;
import com.br.sms.agentcommon.entity.SmsAgentDefaultConfig;
import com.br.sms.agentcommon.entity.SmsAgentPromptRoute;
import com.br.sms.agentcommon.entity.SmsMessage;
import com.br.sms.agentcommon.entity.SmsSession;
import com.br.sms.agentcommon.entity.SmsStrategy;
import com.br.sms.agentcommon.entity.SmsTask;
import com.br.sms.agentcommon.llm.LlmAppGenerateClient;
import com.br.sms.agentcommon.mapper.SmsLlmLogMapper;
import com.br.sms.agentcommon.llm.LlmGenerateRequest;
import com.br.sms.agentcommon.llm.LlmGenerateResponse;
import com.br.sms.agentcommon.mapper.SmsAgentDefaultConfigMapper;
import com.br.sms.agentcommon.mapper.SmsAgentPromptRouteMapper;
import com.br.sms.agentcommon.mapper.SmsCaseMapper;
import com.br.sms.agentcommon.mapper.SmsMessageMapper;
import com.br.sms.agentcommon.mapper.SmsSessionMapper;
import com.br.sms.agentcommon.mapper.SmsStrategyMapper;
import com.br.sms.agentcommon.mapper.SmsTaskMapper;
import com.br.sms.agentcommon.common.enums.ThreadPoolNameEnum;
import com.br.sms.agentcommon.marketing.MarketingSmsReportHttpClient;
import com.br.sms.agentcommon.marketing.dto.MarketingSmsReportRequest;
import com.br.sms.agentcommon.service.ConversationSummaryService;
import com.br.sms.agentcommon.service.SessionMessageForLlmService;
import com.br.sms.agentcommon.util.JsonUtil;
import com.br.sms.agentcommon.util.PhoneUtil;
import com.br.sms.agentcommon.util.SmsSessionByTaskPager;
import com.middleheaven.tpdynamicmetric.executor.TpDynamicExecutor;
import com.middleheaven.tpdynamicmetric.executor.TpDynamicExecutorFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 对话总结服务实现：从 sms_agent_default_config(key=SUMMARY) 取提示词，
 * 对有用户回复的会话调用 LLM 生成摘要写入 sms_session.summary，并写 sms_llm_log。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ConversationSummaryServiceImpl implements ConversationSummaryService {

    private static final String DEFAULT_CONFIG_KEY_SUMMARY = "SUMMARY";
    private static final String PROMPT_TYPE_SUMMARY = "SUMMARY";
    private static final int SUMMARY_SESSION_POOL_CORE = 5;
    private static final int SUMMARY_SESSION_POOL_MAX = 10;

    private final SmsAgentDefaultConfigMapper defaultConfigMapper;
    private final SmsTaskMapper taskMapper;
    private final SmsStrategyMapper strategyMapper;
    private final SmsSessionMapper sessionMapper;
    private final SmsMessageMapper messageMapper;
    private final SmsAgentPromptRouteMapper promptRouteMapper;
    private final LlmAppGenerateClient llmAppGenerateClient;
    private final SmsLlmLogMapper llmLogMapper;
    private final SessionMessageForLlmService sessionMessageForLlmService;
    private final AlarmApiClient alarmClient;
    private final SmsCaseMapper caseMapper;
    private final MarketingSmsReportHttpClient marketingSmsReportHttpClient;

    private TpDynamicExecutor summarySessionExecutor;

    private TpDynamicExecutor getSummarySessionExecutor() {
        if (summarySessionExecutor == null) {
            summarySessionExecutor = TpDynamicExecutorFactory.getThreadPool(
                    ThreadPoolNameEnum.CONVERSATION_SUMMARY.getName(),
                    SUMMARY_SESSION_POOL_CORE,
                    SUMMARY_SESSION_POOL_MAX);
        }
        return summarySessionExecutor;
    }

    @Override
    public void processTask(SmsTask task) {
        if (task == null || task.getId() == null) {
            return;
        }
        String summaryPrompt = getSummaryPrompt();
        if (summaryPrompt == null || summaryPrompt.isBlank()) {
            log.warn("对话总结提示词未配置(key={})，跳过任务 taskId={}", DEFAULT_CONFIG_KEY_SUMMARY, task.getId());
            markTaskSummaryDone(task);
            return;
        }
        SmsStrategy strategy = strategyMapper.selectById(task.getStrategyId());
        if (strategy == null || strategy.getAgentConfigId() == null) {
            log.warn("任务无有效策略或编排，跳过对话总结 taskId={}", task.getId());
            markTaskSummaryDone(task);
            return;
        }
        Long agentConfigId = strategy.getAgentConfigId();
        Long lastSessionId = null;
        while (true) {
            List<SmsSession> sessions = SmsSessionByTaskPager.selectAscIdPage(sessionMapper, task.getId(), lastSessionId);
            if (CollectionUtils.isEmpty(sessions)) {
                break;
            }
            List<CompletableFuture<Void>> futures = new ArrayList<>(sessions.size());
            for (SmsSession session : sessions) {
                futures.add(CompletableFuture.runAsync(() -> {
                    try {
                        processOneSession(session, agentConfigId, strategy, summaryPrompt);
                    } catch (Exception e) {
                        String errorMsg = String.format("会话摘要生成异常 sessionId: %s, taskId: %s", session.getId(), task.getId());
                        alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "会话摘要异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
                    }
                    try {
                        reportAfterSummaryForSession(strategy, session);
                    } catch (Exception e) {
                        log.error("营销回调未预期异常 sessionId={} taskId={}", session.getId(), task.getId(), e);
                        alarmClient.sendAlarm(
                                String.format("营销回调异常 sessionId=%s taskId=%s %s", session.getId(), task.getId(), e.getMessage()),
                                "营销回调异常",
                                AlarmSendCodeEnum.THIRD_PARTY_API_ERROR.getCode());
                    }
                }, getSummarySessionExecutor()));
            }
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            lastSessionId = sessions.get(sessions.size() - 1).getId();
        }
        markTaskSummaryDone(task);
    }

    @Override
    public void processSessionForTerminate(SmsSession session) {
        if (session == null || session.getId() == null || session.getTaskId() == null) {
            return;
        }
        String summaryPrompt = getSummaryPrompt();
        if (summaryPrompt == null || summaryPrompt.isBlank()) {
            log.warn("对话总结提示词未配置(key={})，跳过会话 sessionId={}", DEFAULT_CONFIG_KEY_SUMMARY, session.getId());
            return;
        }
        SmsTask task = taskMapper.selectById(session.getTaskId());
        if (task == null) {
            return;
        }
        SmsStrategy strategy = task.getStrategyId() != null ? strategyMapper.selectById(task.getStrategyId()) : null;
        if (strategy == null || strategy.getAgentConfigId() == null) {
            log.warn("会话对应任务无有效策略或编排，跳过对话总结 sessionId={}", session.getId());
            return;
        }
        try {
            processOneSession(session, strategy.getAgentConfigId(), strategy, summaryPrompt);
        } catch (Exception e) {
            String errorMsg = String.format("终止场景会话摘要生成异常 sessionId: %s", session.getId());
            alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "会话摘要异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
        }
    }

    private void processOneSession(SmsSession session, Long agentConfigId, SmsStrategy strategy, String summaryPrompt) {
        Long sessionId = session.getId();
        boolean hasReceive = messageMapper.selectCount(
                new LambdaQueryWrapper<SmsMessage>()
                        .eq(SmsMessage::getSessionId, sessionId)
                        .eq(SmsMessage::getMessageType, MessageTypeEnum.RECEIVE.getCode())
                        .eq(SmsMessage::getIsDelete, 0)) > 0;
        if (!hasReceive) {
            return;
        }
        List<ChatMessageForLlm> list = sessionMessageForLlmService.listMessagesForLlm(sessionId,
                Set.of(MessageTypeEnum.SEND.getCode(), MessageTypeEnum.RECEIVE.getCode()));
        if (CollectionUtils.isEmpty(list)) {
            return;
        }
        String userContent = list.stream()
                .map(m -> m.getRole() + ": " + (m.getContent() != null ? m.getContent() : ""))
                .collect(Collectors.joining("\n"));
        String llmMerchantId = resolveLlmMerchantId(agentConfigId);
        if (llmMerchantId == null) {
            return;
        }
        LlmGenerateRequest genReq = new LlmGenerateRequest();
        genReq.setLlmMerchantId(llmMerchantId);
        genReq.setMessages(List.of(
                message("system", summaryPrompt),
                message("user", userContent)));
        LlmGenerateResponse response;
        try {
            response = llmAppGenerateClient.generate(genReq);
        } catch (RetryableException e) {
            log.error("对话总结 LLM 调用重试耗尽仍失败，sessionId: {}, error: {}", session.getId(), e.getMessage(), e);
            response = null;
        }
        String summaryText = (response != null && response.getData() != null) ? response.getData().getFinalContent() : null;
        session.setSummary(summaryText);
        session.setUpdateTime(LocalDateTime.now());
        sessionMapper.updateById(session);
        writeLlmLog(session, strategy, agentConfigId, summaryPrompt, userContent, genReq, response, response != null && summaryText != null);
    }

    private String getSummaryPrompt() {
        SmsAgentDefaultConfig config = defaultConfigMapper.selectOne(
                new LambdaQueryWrapper<SmsAgentDefaultConfig>()
                        .eq(SmsAgentDefaultConfig::getKey, DEFAULT_CONFIG_KEY_SUMMARY)
                        .eq(SmsAgentDefaultConfig::getIsDelete, 0)
                        .last("LIMIT 1"));
        return config != null ? config.getValue() : null;
    }

    private String resolveLlmMerchantId(Long agentConfigId) {
        if (agentConfigId == null) {
            return null;
        }
        SmsAgentPromptRoute route = promptRouteMapper.selectOne(
                new LambdaQueryWrapper<SmsAgentPromptRoute>()
                        .eq(SmsAgentPromptRoute::getAgentConfigId, agentConfigId)
                        .eq(SmsAgentPromptRoute::getPromptType, PROMPT_TYPE_SUMMARY)
                        .eq(SmsAgentPromptRoute::getIsDelete, 0)
                        .last("LIMIT 1"));
        return route != null ? route.getLlmMerchantId() : null;
    }

    private static LlmGenerateRequest.LlmMessage message(String role, String content) {
        LlmGenerateRequest.LlmMessage m = new LlmGenerateRequest.LlmMessage();
        m.setRole(role);
        m.setContent(content);
        return m;
    }

    /**
     * 与 LlmAppGenerateClient 发送体一致：llmMerchantId + messages 为 JSON 字符串，用于写 log 的原始入参。
     */
    private static String buildRawGenerateRequestJson(LlmGenerateRequest request) {
        if (request == null) {
            return null;
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("llmMerchantId", request.getLlmMerchantId());
        body.put("messages", request.getMessages() != null ? JsonUtil.toJson(request.getMessages()) : "[]");
        return JsonUtil.toJson(body);
    }

    /**
     * SUMMARY 场景：将 LLM 调用前后原始入参、返参写入 sms_llm_log。
     */
    private void writeLlmLog(SmsSession session, SmsStrategy strategy, Long agentConfigId,
                             String systemPrompt, String userPrompt, LlmGenerateRequest request,
                             LlmGenerateResponse response, boolean success) {
        SmsAgentPromptRoute route = promptRouteMapper.selectOne(
                new LambdaQueryWrapper<SmsAgentPromptRoute>()
                        .eq(SmsAgentPromptRoute::getAgentConfigId, agentConfigId)
                        .eq(SmsAgentPromptRoute::getPromptType, PROMPT_TYPE_SUMMARY)
                        .eq(SmsAgentPromptRoute::getIsDelete, 0)
                        .last("LIMIT 1"));
        SmsLlmLog logEntity = new SmsLlmLog();
        logEntity.setApiCode(session.getApiCode());
        logEntity.setPhone(session.getPhone());
        logEntity.setCaseNo(session.getCaseNo());
        logEntity.setStrategyId(strategy != null ? strategy.getId() : null);
        logEntity.setTaskId(session.getTaskId());
        logEntity.setAgentConfigId(agentConfigId);
        logEntity.setSessionId(session.getId());
        logEntity.setPromptType(PROMPT_TYPE_SUMMARY);
        logEntity.setRouteMode(route != null ? route.getRouteMode() : null);
        logEntity.setLlmMerchantName(route != null ? route.getLlmMerchantName() : null);
        logEntity.setSystemPrompt(systemPrompt);
        logEntity.setUserPrompt(userPrompt != null ? userPrompt : "");
        logEntity.setLlmRequest(buildRawGenerateRequestJson(request));
        logEntity.setLlmResponse(response != null ? JsonUtil.toJson(response) : null);
        logEntity.setStatus(success ? LlmInvokeStatusEnum.SUCCESS.getCode() : LlmInvokeStatusEnum.FAIL.getCode());
        if (!success) {
            logEntity.setErrorMessage("LLM 返回为空或调用失败");
        }
        LocalDateTime now = LocalDateTime.now();
        logEntity.setCreateTime(now);
        logEntity.setUpdateTime(now);
        logEntity.setIsDelete(0);
        llmLogMapper.insert(logEntity);
    }

    /**
     * 营销侧交互结果上报：摘要子任务内顺序调用，与 LLM 摘要解耦（无用户回复的会话仍会尝试上报）。
     */
    private void reportAfterSummaryForSession(SmsStrategy strategy, SmsSession session) {
        if (strategy == null || session == null) {
            log.warn("营销回调跳过：strategy 或 session 为空");
            return;
        }
        reportMarketingOneSession(strategy, session);
    }

    private void reportMarketingOneSession(SmsStrategy strategy, SmsSession session) {
        if (session.getCaseId() == null) {
            log.warn("营销回调跳过：会话无 caseId sessionId={} taskId={}", session.getId(), session.getTaskId());
            return;
        }
        SmsCase smsCase = caseMapper.selectById(session.getCaseId());
        if (smsCase == null) {
            log.warn("营销回调跳过：案件不存在 caseId={} sessionId={}", session.getCaseId(), session.getId());
            return;
        }
        String sendTo = PhoneUtil.getDecryptedPhone(smsCase.getPhone(), smsCase.getEncrypt());
        if (sendTo == null || sendTo.isBlank()) {
            log.warn("营销回调跳过：解密手机号为空 caseId={} sessionId={}", smsCase.getId(), session.getId());
            return;
        }
        Long sessionId = session.getId();
        List<ChatMessageForLlm> llmMessages = sessionMessageForLlmService.listMessagesForLlm(sessionId,
                Set.of(MessageTypeEnum.SEND.getCode(), MessageTypeEnum.RECEIVE.getCode()));
        List<MarketingSmsReportRequest.MarketingSmsReportChatItem> chatHistory = new ArrayList<>();
        if (!CollectionUtils.isEmpty(llmMessages)) {
            for (ChatMessageForLlm m : llmMessages) {
                MarketingSmsReportRequest.MarketingSmsReportChatItem item = new MarketingSmsReportRequest.MarketingSmsReportChatItem();
                item.setRole(m.getRole());
                item.setTimestamp(m.getTimestamp());
                item.setContent(m.getContent() != null ? m.getContent() : "");
                chatHistory.add(item);
            }
        }
        long reachSendCount = messageMapper.selectCount(
                new LambdaQueryWrapper<SmsMessage>()
                        .eq(SmsMessage::getSessionId, sessionId)
                        .eq(SmsMessage::getMessageType, MessageTypeEnum.SEND.getCode())
                        .eq(SmsMessage::getSendStatus, SendStatusEnum.REACH_SUCCESS.getCode())
                        .eq(SmsMessage::getIsDelete, 0));
        int sendNum = reachSendCount > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) reachSendCount;

        MarketingSmsReportRequest req = new MarketingSmsReportRequest();
        req.setApiCode(smsCase.getApiCode());
        req.setSendTo(sendTo);
        req.setRequestId(smsCase.getRequestId());
        req.setSendNum(sendNum);
        MarketingSmsReportRequest.MarketingSmsReportContent content = new MarketingSmsReportRequest.MarketingSmsReportContent();
        content.setStrategyId(strategy.getId() != null ? String.valueOf(strategy.getId()) : null);
        content.setStrategyName(strategy.getStrategyName());
        content.setChatHistory(chatHistory);
        req.setContent(content);

        long reportStartNanos = System.nanoTime();
        try {
            marketingSmsReportHttpClient.postReport(req);
            long costMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - reportStartNanos);
            log.warn("营销回调调用成功 apiCode={} requestId={} sendNum={} costMs={}",
                    req.getApiCode(), req.getRequestId(), req.getSendNum(), costMs);
        } catch (RetryableException e) {
            long costMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - reportStartNanos);
            log.warn("营销回调调用失败 apiCode={} requestId={} sendNum={} costMs={} err={}",
                    req.getApiCode(), req.getRequestId(), req.getSendNum(), costMs, e.getMessage());
        } catch (Exception e) {
            long costMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - reportStartNanos);
            log.warn("营销回调调用失败 apiCode={} requestId={} sendNum={} costMs={} err={}",
                    req.getApiCode(), req.getRequestId(), req.getSendNum(), costMs, e.getMessage());
            throw e;
        }
    }

    private void markTaskSummaryDone(SmsTask task) {
        task.setStatus(TaskStatusEnum.SUMMARY_DONE.getCode());
        task.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(task);
    }
}

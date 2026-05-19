package com.br.sms.agenttask.provider.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.br.sms.agentcommon.aop.RetryableException;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.entity.SmsAgentPromptRoute;
import com.br.sms.agentcommon.llm.DecisionLlmCaller;
import com.br.sms.agentcommon.llm.LlmAppGenerateClient;
import com.br.sms.agentcommon.llm.LlmGenerateRequest;
import com.br.sms.agentcommon.llm.LlmGenerateResponse;
import com.br.sms.agentcommon.llm.dto.DecisionLlmCallResult;
import com.br.sms.agentcommon.llm.dto.LlmDecisionRequest;
import com.br.sms.agentcommon.mapper.SmsAgentPromptRouteMapper;
import com.br.sms.agenttask.provider.LlmService;
import com.br.sms.agenttask.provider.dto.LlmSummaryRequest;
import com.br.sms.agenttask.provider.dto.LlmSummaryResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * LLM 服务实现：统一通过 LlmAppGenerateClient.generate 调用，按场景拼装 messages。
 * 配置未就绪或调用失败时 decision/summary/tagging/ruleGen 返回 null，调用方不写 llm_log。
 *
 * @author Generated
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LlmServiceImpl implements LlmService {

    private static final String PROMPT_TYPE_DECISION = "DECISION";
    private static final String PROMPT_TYPE_SUMMARY = "SUMMARY";
    private static final String PROMPT_TYPE_TAGGING = "TAGGING";
    private static final String PROMPT_TYPE_RULE_GEN = "RULE_GEN";

    private final DecisionLlmCaller decisionLlmCaller;
    private final LlmAppGenerateClient llmAppGenerateClient;
    private final SmsAgentPromptRouteMapper promptRouteMapper;
    private final AlarmApiClient alarmClient;

    @Override
    public String getLlmMerchantIdForDecision(Long agentConfigId) {
        return resolveLlmMerchantId(agentConfigId, PROMPT_TYPE_DECISION);
    }

    @Override
    public DecisionLlmCallResult decision(LlmDecisionRequest request) {
        if (request == null) {
            return new DecisionLlmCallResult(null, null, "请求为空", null, null);
        }
        String llmMerchantId = request.getLlmMerchantId();
        if (llmMerchantId == null || llmMerchantId.isBlank()) {
            llmMerchantId = resolveLlmMerchantId(request.getAgentConfigId(), PROMPT_TYPE_DECISION);
        }
        if (llmMerchantId == null || llmMerchantId.isBlank()) {
            log.warn("LLM 决策未配置路由或模型，agentConfigId={}", request.getAgentConfigId());
            if (alarmClient != null) {
                String errorMsg = String.format("LLM 决策未配置路由或模型，agentConfigId=%s", request.getAgentConfigId());
                alarmClient.sendAlarm(errorMsg, "LLM决策路由异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            }
            return new DecisionLlmCallResult(null, null, "未配置 DECISION 路由", null, null);
        }
        request.setLlmMerchantId(llmMerchantId);
        return decisionLlmCaller.call(request);
    }

    @Override
    public LlmSummaryResponse summary(LlmSummaryRequest request) {
        if (request == null || request.getSummaryPrompt() == null) {
            return null;
        }
        String llmMerchantId = resolveLlmMerchantId(request.getAgentConfigId(), PROMPT_TYPE_SUMMARY);
        if (llmMerchantId == null) {
            log.warn("LLM 对话总结未配置路由或模型，agentConfigId={}", request.getAgentConfigId());
            return null;
        }
        String userContent = request.getMessages() != null && !request.getMessages().isEmpty()
                ? request.getMessages().stream()
                .map(m -> (m.getRole() != null ? m.getRole() : "") + ": " + (m.getContent() != null ? m.getContent() : ""))
                .collect(Collectors.joining("\n"))
                : "";
        LlmGenerateRequest genReq = new LlmGenerateRequest();
        genReq.setLlmMerchantId(llmMerchantId);
        genReq.setMessages(List.of(
                message("system", request.getSummaryPrompt()),
                message("user", userContent)
        ));
        LlmGenerateResponse resp;
        try {
            resp = llmAppGenerateClient.generate(genReq);
        } catch (RetryableException e) {
            log.error("LLM 总结调用重试耗尽仍失败，agentConfigId: {}, error: {}", request.getAgentConfigId(), e.getMessage(), e);
            return null;
        }
        return mapToSummaryResponse(resp);
    }

    @Override
    public String tagging(Long agentConfigId, String content, String prompt) {
        if (prompt == null) {
            return null;
        }
        String llmMerchantId = resolveLlmMerchantId(agentConfigId, PROMPT_TYPE_TAGGING);
        if (llmMerchantId == null) {
            log.warn("LLM 打标未配置路由或模型，agentConfigId={}", agentConfigId);
            return null;
        }
        LlmGenerateRequest genReq = new LlmGenerateRequest();
        genReq.setLlmMerchantId(llmMerchantId);
        genReq.setMessages(List.of(
                message("system", prompt),
                message("user", content != null ? content : "[]")
        ));
        LlmGenerateResponse resp;
        try {
            resp = llmAppGenerateClient.generate(genReq);
        } catch (RetryableException e) {
            log.error("LLM 打标调用重试耗尽仍失败，agentConfigId: {}, error: {}", agentConfigId, e.getMessage(), e);
            return null;
        }
        if (resp == null || resp.getData() == null) {
            return null;
        }
        return resp.getData().getFinalContent();
    }

    @Override
    public String ruleGen(Long agentConfigId, String scenario, String prompt, String userContent) {
        if (prompt == null) {
            return null;
        }
        String llmMerchantId = resolveLlmMerchantId(agentConfigId, PROMPT_TYPE_RULE_GEN);
        if (llmMerchantId == null) {
            log.warn("LLM 规则生成未配置路由或模型，agentConfigId={}", agentConfigId);
            return null;
        }
        LlmGenerateRequest genReq = new LlmGenerateRequest();
        genReq.setLlmMerchantId(llmMerchantId);
        genReq.setMessages(List.of(
                message("system", prompt),
                message("user", userContent != null ? userContent : "[]")
        ));
        LlmGenerateResponse resp;
        try {
            resp = llmAppGenerateClient.generate(genReq);
        } catch (RetryableException e) {
            log.error("LLM 规则生成调用重试耗尽仍失败，agentConfigId: {}, error: {}", agentConfigId, e.getMessage(), e);
            return null;
        }
        if (resp == null || resp.getData() == null) {
            return null;
        }
        return resp.getData().getFinalContent();
    }

    /**
     * 通过 agent_config_id + prompt_type 查路由，直接取 route 上的 llm_merchant_id（不再查 sms_llm_model）
     */
    private String resolveLlmMerchantId(Long agentConfigId, String promptType) {
        if (agentConfigId == null || promptType == null) {
            return null;
        }
        SmsAgentPromptRoute route = promptRouteMapper.selectOne(
                new LambdaQueryWrapper<SmsAgentPromptRoute>()
                        .eq(SmsAgentPromptRoute::getAgentConfigId, agentConfigId)
                        .eq(SmsAgentPromptRoute::getPromptType, promptType)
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

    private static LlmSummaryResponse mapToSummaryResponse(LlmGenerateResponse resp) {
        if (resp == null || resp.getData() == null) {
            return null;
        }
        LlmSummaryResponse out = new LlmSummaryResponse();
        out.setSummary(resp.getData().getFinalContent());
        return out;
    }
}

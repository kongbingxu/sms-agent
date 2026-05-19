package com.br.sms.agentcommon.llm.dto;

import com.br.sms.agentcommon.dto.ChatMessageForLlm;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * DECISION 请求组装：与回复流程、调试沙箱共用同一套字段组装方式。
 *
 * @author Generated
 */
public final class LlmDecisionRequestBuilder {

    private LlmDecisionRequestBuilder() {
    }

    /**
     * 按用户回复流程同一套字段组装 DECISION 请求。
     *
     * @param businessRulePrompt  业务规则提示词
     * @param userProfile         用户画像（case.variables / mockVariable 解析结果）
     * @param chatHistory         对话历史（含 timestamp）
     * @param availableTemplates  当前可用模板列表
     * @param userContent         当前轮用户输入
     * @param llmMerchantId       模型路由，可为 null（调用方后续 set）
     * @param agentConfigId       编排配置 ID
     * @param callSummary         电话催记（sms_case.call_summary），可选；为 null 时表示无催记，与线上/沙箱未传一致，不影响 LLM
     * @return 组装好的 LlmDecisionRequest
     */
    public static LlmDecisionRequest build(String businessRulePrompt,
                                           Map<String, Object> userProfile,
                                           List<ChatMessageForLlm> chatHistory,
                                           List<DecisionTemplateItem> availableTemplates,
                                           String userContent,
                                           String llmMerchantId,
                                           Long agentConfigId,
                                           String callSummary) {
        LlmDecisionRequest request = new LlmDecisionRequest();
        request.setAgentConfigId(agentConfigId);
        request.setBusinessRulePrompt(businessRulePrompt);
        request.setCallSummary(callSummary);
        request.setUserProfile(userProfile != null ? userProfile : Collections.emptyMap());
        request.setChatHistory(chatHistory != null ? chatHistory : Collections.emptyList());
        request.setAvailableTemplates(availableTemplates != null ? availableTemplates : Collections.emptyList());
        request.setUserContent(userContent != null ? userContent : "");
        request.setLlmMerchantId(llmMerchantId);
        return request;
    }

    /**
     * 与 {@link #build(String, Map, List, List, String, String, Long, String)} 相同，无电话催记（沙箱或兼容旧调用）。
     */
    public static LlmDecisionRequest build(String businessRulePrompt,
                                           Map<String, Object> userProfile,
                                           List<ChatMessageForLlm> chatHistory,
                                           List<DecisionTemplateItem> availableTemplates,
                                           String userContent,
                                           String llmMerchantId,
                                           Long agentConfigId) {
        return build(businessRulePrompt, userProfile, chatHistory, availableTemplates, userContent, llmMerchantId,
                agentConfigId, null);
    }
}

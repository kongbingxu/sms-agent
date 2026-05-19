package com.br.sms.agentcommon.llm.dto;

import com.br.sms.agentcommon.dto.ChatMessageForLlm;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * LLM 决策请求（common 统一入参）。
 * user_profile 仅取自 case.variables；call_summary 对应 sms_case.call_summary（可选，非必填），缺失时按空处理，不影响 LLM 调用；chat_history 带 timestamp；available_templates
 * 为对象列表。
 * @author Generated
 */
@Data
public class LlmDecisionRequest {

    /**
     * 编排配置 ID，用于解析 DECISION 路由的 llm_merchant_id
     */
    private Long agentConfigId;
    /**
     * 业务规则提示词
     */
    private String businessRulePrompt;
    /**
     * 电话催记（案件表 call_summary，接口非必填）。为 null 或空时 system 中仍为合法 JSON，占位符替换为空串，不阻断 DECISION 调用。
     */
    private String callSummary;
    /**
     * 用户画像（仅 case.variables），不入 session.extract
     */
    private Map<String, Object> userProfile;
    /**
     * 对话历史（含 timestamp）
     */
    private List<ChatMessageForLlm> chatHistory;
    /**
     * 当前可用模板列表
     */
    private List<DecisionTemplateItem> availableTemplates;
    /**
     * 当前轮用户输入（拼成 user 消息 content）
     */
    private String userContent;
    /**
     * 模型路由，可选；不传则由调用方按 agentConfigId 解析
     */
    private String llmMerchantId;
}

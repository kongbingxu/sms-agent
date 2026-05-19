package com.br.sms.agenttask.provider;

import com.br.sms.agentcommon.llm.dto.DecisionLlmCallResult;
import com.br.sms.agentcommon.llm.dto.LlmDecisionResponse;
import com.br.sms.agentcommon.llm.dto.LlmDecisionRequest;
import com.br.sms.agenttask.provider.dto.LlmSummaryRequest;
import com.br.sms.agenttask.provider.dto.LlmSummaryResponse;

/**
 * LLM服务接口
 * 
 * @author Generated
 */
public interface LlmService {

    /**
     * 解析 DECISION 场景的 LLM 路由商户 ID，供调用 LLM 前校验使用。
     * @param agentConfigId 编排配置 ID
     * @return 路由对应的 llmMerchantId，未配置时返回 null
     */
    String getLlmMerchantIdForDecision(Long agentConfigId);

    /**
     * 决策选择模板（入返参使用 common 统一 DTO）。返回 Result 含 decision 与 responseCode/responseMessage，便于写 log。
     * 调用前可先通过 getLlmMerchantIdForDecision 校验路由；若未校验且路由未配置，内部会打日志并告警后返回错误结果。
     */
    DecisionLlmCallResult decision(LlmDecisionRequest request);

    /**
     * 对话总结
     */
    LlmSummaryResponse summary(LlmSummaryRequest request);

    /**
     * AI打标（TAGGING 场景）
     * @param agentConfigId 编排配置ID，用于解析 TAGGING 路由的 llm_merchant_id；未配置或失败返回 null
     * @param content user.content：JSON 数组字符串，每项 {"id": Long, "content": "..."}，id 为 engine_template_id
     * @param prompt system.content：tagging_prompt（元提示词，变量已替换）
     * @return 打标结果 JSON 字符串（模板 id → 标签名），未配置或失败返回 null
     */
    String tagging(Long agentConfigId, String content, String prompt);

    /**
     * 规则生成（RULE_GEN 场景）
     * @param agentConfigId 编排配置ID，用于解析 RULE_GEN 路由的 llm_merchant_id；未配置或失败返回 null
     * @param scenario 场景描述（可选）
     * @param prompt system.content：rule_gen_prompt（变量已替换）
     * @param userContent user.content：已选模版及标签的 JSON 数组字符串
     * @return 生成的业务规则文本（Markdown/纯文本），未配置或失败返回 null
     */
    String ruleGen(Long agentConfigId, String scenario, String prompt, String userContent);
}

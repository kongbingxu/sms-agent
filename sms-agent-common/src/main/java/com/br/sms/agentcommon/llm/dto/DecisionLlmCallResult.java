package com.br.sms.agentcommon.llm.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 决策 LLM 调用结果：含决策响应与原始 code/message，便于写 log 的 error_message；
 * 含原始入返参 JSON，供 log 表 llm_request/llm_response 落库。
 *
 * @author Generated
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DecisionLlmCallResult {

    /** 决策结果，调用失败或未配置时为 null */
    private LlmDecisionResponse decision;
    /** LLM 接口返回的 code，成功为 "000000" */
    private String responseCode;
    /** LLM 接口返回的 message，非 000000 时记录 */
    private String responseMessage;
    /** 原始请求 JSON（LlmGenerateRequest：llmMerchantId + messages），未调用时为 null */
    private String rawLlmRequestJson;
    /** 原始响应 JSON（LlmGenerateResponse：code、message、data），未调用或失败时为 null */
    private String rawLlmResponseJson;
}

package com.br.sms.agentcommon.llm;

import lombok.Data;

import java.util.List;

/**
 * LLM 内容生成接口（/v1/llm/App/generate）入参
 * 约定：不传 variableMap；system.content 中变量在调用前已替换
 *
 * @author Generated
 */
@Data
public class LlmGenerateRequest {

    /**
     * 业务 ID，对应 sms_llm_model.llm_merchant_id
     */
    private String llmMerchantId;

    /**
     * 对话消息，至少含 system 与 user 各一条
     */
    private List<LlmMessage> messages;

    @Data
    public static class LlmMessage {
        private String role;
        private String content;
    }
}

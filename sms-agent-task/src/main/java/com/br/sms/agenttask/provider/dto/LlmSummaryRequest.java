package com.br.sms.agenttask.provider.dto;

import lombok.Data;

import java.util.List;

/**
 * LLM对话总结请求
 * 
 * @author Generated
 */
@Data
public class LlmSummaryRequest {

    /**
     * 编排配置ID，用于解析 SUMMARY 路由的 llm_model_id → llm_merchant_id
     */
    private Long agentConfigId;

    /**
     * 会话消息列表
     */
    private List<Message> messages;

    /**
     * 总结提示词
     */
    private String summaryPrompt;

    /**
     * 模型路由
     */
    private String llmMerchantId;

    @Data
    public static class Message {
        private String role;
        private String content;
        private Long timestamp;
    }
}

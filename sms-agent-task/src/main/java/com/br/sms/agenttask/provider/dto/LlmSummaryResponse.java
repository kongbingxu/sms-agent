package com.br.sms.agenttask.provider.dto;

import lombok.Data;

import java.util.Map;

/**
 * LLM对话总结响应
 * 
 * @author Generated
 */
@Data
public class LlmSummaryResponse {

    /**
     * 会话摘要
     */
    private String summary;

    /**
     * 提取信息（JSON格式）
     */
    private Map<String, Object> extract;
}

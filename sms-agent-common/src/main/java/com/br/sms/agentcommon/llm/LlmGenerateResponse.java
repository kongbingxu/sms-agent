package com.br.sms.agentcommon.llm;

import lombok.Data;

import java.util.Map;

/**
 * LLM 内容生成接口（/voice/llmApp/generate）返参 data 结构
 * 成功时 code 为字符串 "000000"；timestamp 为时间戳字符串（毫秒，如 "1773283486002"）。
 * 决策类还会包含 selectedTemplate、llmThought、confidence 等。
 *
 * @author Generated
 */
@Data
public class LlmGenerateResponse {

    /** 成功为 "000000" */
    private String code;
    private String message;
    private LlmGenerateData data;

    @Data
    public static class LlmGenerateData {
        private String appName;
        private String appCode;
        private Long llmMerchantId;
        private String llmMerchantName;
        /**
         * 打标为 JSON 字符串，规则生成为 Markdown，决策为 JSON 等；若为决策场景仅作记录，发送内容用本系统填充结果
         */
        private String finalContent;
        /**
         * 决策类返回：选中模板 id（engine_template_id）与变量
         */
        private SelectedTemplate selectedTemplate;
        /**
         * 决策类返回：思考过程
         */
        private String llmThought;
        /**
         * 决策类返回：置信度
         */
        private Double confidence;
        /** 时间戳（毫秒），如 "1773283486002" */
        private String timestamp;
    }

    @Data
    public static class SelectedTemplate {
        /**
         * 选中的模板 ID，即 engine_template_id（Long）
         */
        private Long selectedTemplateId;
        private Map<String, Object> variables;
    }
}

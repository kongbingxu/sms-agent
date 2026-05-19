package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * LLM 模型下拉项（来自 sms_llm_model，供前端「模型」下拉框）
 */
@Schema(description = "LLM 模型下拉项：路由 id、展示名")
@Data
public class LlmModelOptionVO {

    @Schema(description = "路由 id，对应 generate 的 llmMerchantId，前端用作 value")
    private String llmMerchantId;

    @Schema(description = "路由名称/模型展示名，前端下拉展示")
    private String llmMerchantName;
}

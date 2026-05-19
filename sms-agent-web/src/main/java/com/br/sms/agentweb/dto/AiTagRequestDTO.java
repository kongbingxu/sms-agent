package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * AI 打标请求 DTO
 * 仅对 bindings 中 tagName 为空的项调用 LLM 打标，结果不写业务表，由前端展示后随「保存编排」提交。
 */
@Schema(description = "AI 打标请求：编排ID、打标提示词、已勾选模板列表（仅对 tagName 为空的项打标）")
@Data
public class AiTagRequestDTO {

    @Schema(description = "编排配置ID，可选，用于写 sms_llm_log")
    private Long agentConfigId;

    @Schema(description = "打标使用的路由：route_mode=1 时 llm_merchant_id 必填")
    private RuleGenerateDTO.RouteFields route;

    @Schema(description = "智能打标提示词（元提示词），必填")
    @NotNull(message = "打标提示词不能为空")
    private String taggingPrompt;

    @Schema(description = "当前已勾选模板列表，每条 engineTemplateId、templateName、templateContent 必填；仅对 tagName 为空的项调用 LLM 打标")
    @NotEmpty(message = "bindings不能为空")
    private List<RuleGenerateDTO.TemplateTagItem> bindings;
}

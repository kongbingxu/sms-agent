package com.br.sms.agentcommon.llm.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Map;

/**
 * LLM 决策响应（common 统一返参）。
 * 客户回复流程不填 content；沙箱填 content = 变量填充后的发送内容。
 *
 * @author Generated
 */
@Schema(description = "LLM 决策响应：选中模板、变量、思考过程、置信度；沙箱会多返回 content（变量填充后的发送内容）")
@Data
public class LlmDecisionResponse {

    @Schema(description = "选中的模板 ID（engine_template_id）")
    private Long selectedTemplateId;
    @Schema(description = "选中的标签 ID")
    private Long selectedTagId;
    @Schema(description = "模板变量 key-value")
    private Map<String, Object> variables;
    @Schema(description = "AI 思考过程")
    private String thought;
    @Schema(description = "置信度 0~1")
    private Double confidence;
    @Schema(description = "变量填充后的发送内容；仅沙箱接口填充，客户回复流程为 null")
    private String content;
}

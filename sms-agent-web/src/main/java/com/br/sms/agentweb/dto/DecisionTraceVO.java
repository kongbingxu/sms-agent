package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Map;

/**
 * 决策溯源 VO（单条系统回复的决策详情）
 */
@Schema(description = "决策溯源：策略、模板、变量、LLM 思考、置信度")
@Data
public class DecisionTraceVO {
    @Schema(description = "溯源ID")
    private String traceId;
    @Schema(description = "策略编号")
    private String strategyCode;
    @Schema(description = "策略名称")
    private String strategyName;
    @Schema(description = "模板编码")
    private String templateCode;
    @Schema(description = "模板名称")
    private String templateName;
    @Schema(description = "模板变量键值对")
    private String variables;
    @Schema(description = "决策思考过程")
    private String thought;
    @Schema(description = "置信度")
    private String confidence;
}

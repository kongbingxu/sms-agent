package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 加载 Agent 编排配置响应 VO（编排配置 + 全部模板及勾选/标签）
 *
 * @author Generated
 */
@Schema(description = "加载编排配置响应：编排配置 + 模板列表及勾选/标签、可选模型、提示词路由")
@Data
public class AgentConfigLoadVO {

    @Schema(description = "编排配置主键ID，无编排时为空")
    private Long id;

    @Schema(description = "初始激活模板的引擎模板ID，sms_template.engine_template_id，前端用此标识")
    private Long initialEngineTemplateId;

    @Schema(description = "智能打标提示词（元提示词）")
    private String taggingPrompt;

    @Schema(description = "业务规则生成提示词（元提示词）")
    private String ruleGenPrompt;

    @Schema(description = "业务规则提示词（AI生成）")
    private String businessRulePrompt;

    @Schema(description = "对话总结提示词（元提示词）")
    private String summaryPrompt;

    @Schema(description = "模拟变量 JSON")
    private String mockVariable;

    @Schema(description = "短信静默开始时间")
    private String slientStartTime;

    @Schema(description = "短信静默结束时间")
    private String slientEndTime;

    @Schema(description = "四类提示词的路由配置，空白策略首次加载时返回默认 4 条 routeMode=1")
    private List<AgentConfigDTO.PromptRouteItem> promptRoutes;

    @Schema(description = "可选模型列表，来自 sms_llm_model，供前端模型下拉")
    private List<LlmModelOptionVO> availableLlmModels;

    @Schema(description = "模板列表，含是否勾选、tagName、tagSource，仅返回 engineTemplateId")
    private List<TemplateWithBindingVO> templates;
}

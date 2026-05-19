package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * Agent编排配置DTO
 *
 * @author Generated
 */
@Schema(description = "Agent 编排配置：提示词、策略ID、标签模板绑定、提示词路由")
@Data
public class AgentConfigDTO {

    @Schema(description = "主键ID，更新时必填")
    private Long id;

    @Schema(description = "初始激活模板的引擎模板ID，前端传此值；后端写库时按 api_code+engineTemplateId 解析 template 主键存 initial_template_id")
    private Long initialEngineTemplateId;

    @Schema(description = "智能打标提示词（元提示词）")
    private String taggingPrompt;

    @Schema(description = "业务规则生成提示词（元提示词）")
    private String ruleGenPrompt;

    @Schema(description = "业务规则提示词（AI生成）")
    private String businessRulePrompt;

    @Schema(description = "对话总结提示词（元提示词）")
    private String summaryPrompt;

    @Schema(description = "模拟变量 JSON，用于调试沙箱的用户画像数据")
    private String mockVariable;

    @Schema(description = "短信静默开始时间（HH:mm 或 HH:mm:ss），保存必填")
    @NotBlank(message = "静默开始时间不能为空")
    private String slientStartTime;

    @Schema(description = "短信静默结束时间（跨日时表示次日时刻），保存必填")
    @NotBlank(message = "静默结束时间不能为空")
    private String slientEndTime;

    @Schema(description = "策略ID，保存编排时回写该策略的 agent_config_id 与 is_effective=1，必填")
    @NotNull(message = "strategyId不能为空")
    private Long strategyId;

    @Schema(description = "本次保存的版本备注，写入快照表 remark，如「初始发布」「调整了 Prompt 模板」，可选，最多 100 字")
    private String snapshotRemark;

    @Schema(description = "标签与模板绑定关系，保存时全量替换")
    private List<BindingItem> bindings;

    @Schema(description = "四类提示词的路由配置：DECISION、TAGGING、RULE_GEN、SUMMARY 各一条")
    private List<PromptRouteItem> promptRoutes;

    @Schema(description = "标签-模板绑定项")
    @Data
    public static class BindingItem {
        @Schema(description = "短信引擎模板ID，sms_template.engine_template_id，必填")
        private Long engineTemplateId;
        @Schema(description = "标签名称，前端上送；绑定表 tag_name 存标签名称")
        private String tagName;
        @Schema(description = "标签来源")
        private Integer tagSource;
    }

    @Schema(description = "单条提示词路由配置，与 sms_agent_prompt_route 对应")
    @Data
    public static class PromptRouteItem {
        @Schema(description = "提示词类型：DECISION/TAGGING/RULE_GEN/SUMMARY")
        private String promptType;
        @Schema(description = "路由模式：1-AI引擎，2-百工")
        private Integer routeMode;
        @Schema(description = "路由id，route_mode=1 时必填，对应 llm_merchant_id")
        private String llmMerchantId;
        @Schema(description = "路由名称，对应 llm_merchant_name")
        private String llmMerchantName;
        @Schema(description = "百工 token，route_mode=2 时使用")
        private String cybotToken;
        @Schema(description = "百工 robotId")
        private String cybotRobotId;
        @Schema(description = "百工 userName")
        private String cybotUserName;
    }
}

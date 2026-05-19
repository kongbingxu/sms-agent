package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * Agent 编排快照 JSON 根结构，用于写入 sms_agent_config_snapshot.snapshot。
 * 含 agentConfig（编排主表快照）、promptRoutes（四类提示词路由）、templateTagBindings（候选回复池勾选及标签）。
 *
 * @author Generated
 */
@Schema(description = "Agent 编排快照结构，内部落库用，含编排主表、提示词路由、模板标签绑定")
@Data
public class AgentConfigSnapshotContent {

    /**
     * 编排主表快照，用于恢复 sms_agent_config
     */
    private AgentConfigSnapshotAgentPart agentConfig;

    /**
     * 四类提示词路由配置，用于恢复 sms_agent_prompt_route
     */
    private List<PromptRouteItem> promptRoutes;

    /**
     * 候选回复池勾选及标签（仅已选绑定），用于恢复 sms_template_tag_binding
     */
    private List<TemplateTagBindingItem> templateTagBindings;

    @Data
    public static class AgentConfigSnapshotAgentPart {
        private Long id;
        /** 初始激活模板ID（短信引擎 engine_template_id） */
        private Long initialEngineTemplateId;
        private String taggingPrompt;
        private String ruleGenPrompt;
        private String businessRulePrompt;
        private String summaryPrompt;
        private String mockVariable;
        /** 与 sms_agent_config.slient_start_time 一致 */
        private String slientStartTime;
        /** 与 sms_agent_config.slient_end_time 一致 */
        private String slientEndTime;
        private String extend;
    }

    @Data
    public static class PromptRouteItem {
        private String promptType;
        private Integer routeMode;
        private String llmMerchantId;
        private String llmMerchantName;
        private String cybotToken;
        private String cybotRobotId;
        private String cybotUserName;
    }

    @Data
    public static class TemplateTagBindingItem {
        /** 模板ID（短信引擎 engine_template_id） */
        private Long engineTemplateId;
        private String tagName;
        private Integer tagSource;
    }
}

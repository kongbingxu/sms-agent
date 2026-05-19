package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/**
 * 调试沙箱请求 DTO。
 * 路由、模板绑定、对话历史、业务规则提示词均由前端传入，不从库查；策略 ID 必填，用于写 llm_log 的 api_code、strategy_id、agent_config_id。
 *
 * @author Generated
 */
@Schema(description = "调试沙箱请求：策略ID、路由、模板列表、对话历史、业务规则、用户输入、模拟变量")
@Data
public class SandboxTestDTO {

    @NotNull(message = "策略ID不能为空")
    @Schema(description = "策略 ID，必填，用于写 llm_log 的 api_code、strategy_id、agent_config_id")
    private Long strategyId;

    @Schema(description = "路由模式，1-AI引擎，2-百工；本期仅 1")
    private Integer routeMode;

    @Schema(description = "路由id，route_mode=1 时必填，用于调用大模型")
    private String llmMerchantId;

    @Schema(description = "路由名称")
    private String llmMerchantName;

    @Schema(description = "百工 token，route_mode=2 时使用")
    private String cybotToken;

    @Schema(description = "百工 robotId")
    private String cybotRobotId;

    @Schema(description = "百工 userName")
    private String cybotUserName;

    @Schema(description = "候选模板列表，每项含 engineTemplateId、keyName、body")
    private List<SandboxTemplateItem> templateList;

    @Schema(description = "对话历史，格式 [{\"role\":\"r\"|\"c\",\"timestamp\":...,\"content\":\"...\"}]")
    private List<ChatHistoryItem> chatHistory;

    @Schema(description = "业务规则提示词，必填")
    @NotBlank(message = "业务规则提示词必填")
    private String businessRulePrompt;

    @Schema(description = "模拟用户输入，当前轮用户消息")
    private String userInput;

    @Schema(description = "可选，非必填。模拟电话催记（对应 sms_case.call_summary）")
    private String callSummary;

    @Schema(description = "模拟变量 JSON，与 LLM 返回的 variables 合并后用于模板变量替换")
    private String mockVariable;

    @Schema(description = "沙箱模板项")
    @Data
    public static class SandboxTemplateItem {
        @Schema(description = "引擎模板ID")
        private Long engineTemplateId;
        @Schema(description = "模板 key 名称")
        private String keyName;
        @Schema(description = "模板内容 body")
        private String body;
    }

    @Schema(description = "对话历史项")
    @Data
    public static class ChatHistoryItem {
        @Schema(description = "角色，r=机器人/回复方，c=客户")
        private String role;
        @Schema(description = "时间戳")
        private Long timestamp;
        @Schema(description = "内容")
        private String content;
    }
}

package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 生成业务规则入参 DTO
 * <p>
 * 前端将编排页当前配置的「规则生成提示词」和「标签-模板绑定关系」直接传入，
 * 后端据此组装 LLM 请求并返回生成的业务规则文本。
 * </p>
 *
 * @author Generated
 */
@Schema(description = "生成业务规则入参：编排ID、规则生成提示词、标签模板绑定列表")
@Data
public class RuleGenerateDTO {

    @Schema(description = "编排配置ID，可选；用于写 llm_log 等")
    private Long agentConfigId;

    @Schema(description = "规则生成使用的路由：route_mode=1 时 llm_merchant_id 必填")
    private RouteFields route;

    @Schema(description = "规则生成提示词，系统元提示词，来自编排配置 ruleGenPrompt")
    @NotBlank(message = "规则生成提示词不能为空")
    private String ruleGenPrompt;

    @Schema(description = "标签与模板的绑定关系列表，当前编排页已勾选的模板及其标签")
    @NotEmpty(message = "标签模板绑定关系不能为空")
    private List<TemplateTagItem> bindings;

    @Schema(description = "标签-模板绑定项")
    @Data
    public static class TemplateTagItem {

        @Schema(description = "标签名称，如身份核验-首问、PTP还款-确认登记")
        private String tagName;

        @Schema(description = "短信引擎模板ID，与加载接口 templates 中的 engineTemplateId 一致")
        private Long engineTemplateId;

        @Schema(description = "模板名称，sms_template.key_name")
        private String templateName;

        @Schema(description = "模板内容，传 sms_template.body 完整内容")
        private String templateContent;

        @Schema(description = "标签来源，1-手动绑定，2-AI打标")
        private Integer tagSource;
    }

    @Schema(description = "路由字段，与 sms_agent_prompt_route 对应；route_mode=1 时 llm_merchant_id 必填")
    @Data
    public static class RouteFields {
        @Schema(description = "路由模式：1-AI引擎，2-百工")
        private Integer routeMode;
        @Schema(description = "路由id，route_mode=1 时必填")
        private String llmMerchantId;
        @Schema(description = "路由名称")
        private String llmMerchantName;
        @Schema(description = "百工 token，route_mode=2 时使用")
        private String cybotToken;
        @Schema(description = "百工 robotId")
        private String cybotRobotId;
        @Schema(description = "百工 userName")
        private String cybotUserName;
    }
}

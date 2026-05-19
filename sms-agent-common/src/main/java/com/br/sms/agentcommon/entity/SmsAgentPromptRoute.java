package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 编排提示词路由配置表
 *
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_agent_prompt_route")
public class SmsAgentPromptRoute extends BaseEntity {

    /**
     * 编排配置ID，关联 sms_agent_config.id
     */
    private Long agentConfigId;

    /**
     * 提示词类型：DECISION-业务规则，TAGGING-智能打标，RULE_GEN-规则生成，SUMMARY-对话总结
     */
    private String promptType;

    /**
     * 路由模式：1-AI引擎，2-百工
     */
    private Integer routeMode;

    /**
     * 路由 id（对应 generate 请求的 llmMerchantId）；route_mode=1 时直接用于调用 LLM
     */
    private String llmMerchantId;

    /**
     * 路由名称（模型展示名），供前端展示与 sms_llm_log.model_route
     */
    private String llmMerchantName;

    /**
     * route_mode=2 时使用
     */
    private String cybotToken;

    /**
     * route_mode=2 时使用
     */
    private String cybotRobotId;

    /**
     * route_mode=2 时使用
     */
    private String cybotUserName;

    /**
     * 扩展
     */
    private String extend;
}

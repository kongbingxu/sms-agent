package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * LLM调用日志表
 *
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_llm_log")
public class SmsLlmLog extends BaseEntity {

    /**
     * 商户ID（冗余字段）
     */
    private String apiCode;

    /**
     * 手机号
     */
    private String phone;

    /**
     * 案件编号
     */
    private String caseNo;

    /**
     * 策略ID（冗余字段）
     */
    private Long strategyId;

    /**
     * 任务ID（冗余字段）
     */
    private Long taskId;

    /**
     * Agent编排配置ID（冗余字段）
     */
    private Long agentConfigId;

    /**
     * 聚合接到的接收消息 id（逗号分隔），DECISION 等场景使用
     */
    @TableField("receive_message_ids")
    private String receiveMessageIds;

    /**
     * 会话ID（冗余字段）
     */
    private Long sessionId;

    /**
     * 提示词类型：DECISION-业务规则，TAGGING-智能打标，RULE_GEN-规则生成，SUMMARY-对话总结
     */
    private String promptType;

    /**
     * 路由模式：1-AI引擎，2-百工
     */
    private Integer routeMode;

    /**
     * 路由名称（route_mode=1 时使用），对应表字段 llm_merchant_name
     */
    private String llmMerchantName;

    /**
     * 系统提示词（完整内容）
     */
    private String systemPrompt;

    /**
     * 用户提示词（完整内容，JSON格式）
     */
    private String userPrompt;

    /**
     * LLM请求参数（JSON格式，包含完整的入参结构）
     */
    private String llmRequest;

    /**
     * LLM响应结果（JSON格式，包含完整的返参结构）
     */
    private String llmResponse;

    /**
     * 选中的模板ID（决策类型时使用）
     */
    private Long selectedTemplateId;

    /**
     * 调用状态（1-成功，2-失败）
     */
    private Integer status;

    /**
     * 错误信息（失败时记录）
     */
    private String errorMessage;

    /**
     * 输入Token数
     */
    private Integer promptTokens;

    /**
     * 输出Token数
     */
    private Integer completionTokens;

    /**
     * 总Token数
     */
    private Integer totalTokens;

    /**
     * 调用成本（元）
     */
    private BigDecimal cost;

    /**
     * 响应时间（毫秒）
     */
    private Integer responseTime;
}

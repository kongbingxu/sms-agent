package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Agent编排配置表 (sms_agent_config)
 *
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_agent_config")
public class SmsAgentConfig extends BaseEntity {

    /**
     * 初始激活模板ID
     */
    private Long initialTemplateId;

    /**
     * 智能打标提示词（元提示词）
     */
    private String taggingPrompt;

    /**
     * 业务规则生成提示词（元提示词）
     */
    private String ruleGenPrompt;

    /**
     * 业务规则提示词（AI生成）
     */
    private String businessRulePrompt;

    /**
     * 对话总结提示词（元提示词）
     */
    private String summaryPrompt;

    /**
     * 模拟变量（JSON格式，用于调试沙箱的用户画像数据）
     */
    private String mockVariable;

    /**
     * 静默开始时间（与库字段 slient_start_time 一致）
     */
    private String slientStartTime;

    /**
     * 静默结束时间（与库字段 slient_end_time 一致）
     */
    private String slientEndTime;

    /**
     * 扩展字段
     */
    private String extend;

    /**
     * 创建人-用户名
     */
    private String createEn;

    /**
     * 更新人-用户名
     */
    private String updateEn;
}

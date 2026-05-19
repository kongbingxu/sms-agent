package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * AI短信默认配置表（如对话总结提示词 key=SUMMARY）
 *
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_agent_default_config")
public class SmsAgentDefaultConfig extends BaseEntity {

    /**
     * 商户ID（apicode），可为空表示全局默认
     */
    private String apiCode;

    /**
     * 配置键（如 SUMMARY）
     */
    @TableField("`key`")
    private String key;

    /**
     * 配置值（如对话总结 system 提示词全文）
     */
    private String value;

    /**
     * 扩展字段
     */
    private String extend;
}

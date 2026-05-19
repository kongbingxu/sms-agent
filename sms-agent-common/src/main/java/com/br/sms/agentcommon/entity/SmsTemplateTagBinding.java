package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 模板标签绑定表
 * 
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_template_tag_binding")
public class SmsTemplateTagBinding extends BaseEntity {

    /**
     * Agent编排配置ID（关联Agent编排，而非策略）
     */
    private Long agentConfigId;

    /**
     * 标签名称（如「身份核验-首问」「PTP还款-确认登记」），表字段 tag_name
     */
    @TableField("tag_name")
    private String tagName;

    /**
     * 模板ID（来自下游短信引擎，表字段 engine_template_id）
     */
    @TableField("engine_template_id")
    private Long engineTemplateId;

    /**
     * 标签来源（1-手动绑定，2-AI打标）
     */
    private Integer tagSource;
}

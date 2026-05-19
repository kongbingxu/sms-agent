package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 模板表（sms_template）
 *
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_template")
public class SmsTemplate extends BaseEntity {

    /**
     * 商户ID（apicode）
     */
    private String apiCode;

    /**
     * 模板ID（来自下游短信引擎，发送短信时使用此 ID）
     */
    private Long engineTemplateId;

    /**
     * 模板名称
     */
    private String keyName;

    /**
     * 模板内容
     */
    private String body;

    /**
     * 扩展字段
     */
    private String extend;
}

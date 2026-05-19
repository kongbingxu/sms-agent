package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 策略配置表 (sms_strategy)
 *
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_strategy")
public class SmsStrategy extends BaseEntity {

    /**
     * 商户ID（apicode）
     */
    private String apiCode;

    /**
     * Agent编排配置ID
     */
    private Long agentConfigId;

    /**
     * 策略编号（自动生成）
     */
    private String strategyCode;

    /**
     * 策略名称
     */
    private String strategyName;

    /**
     * 用户类型
     */
    private String userType;

    /**
     * 扩展字段
     */
    private String extend;

    /**
     * 是否有效 0-否 1-是
     */
    @TableField("is_effective")
    private Integer isEffective;

    /**
     * 创建人-用户名
     */
    private String createEn;

    /**
     * 更新人-用户名
     */
    private String updateEn;
}

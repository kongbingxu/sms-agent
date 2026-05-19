package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * MQ 消费幂等表
 *
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_mq_idempotent")
public class SmsMqIdempotent extends BaseEntity {

    private static final long serialVersionUID = 1L;

    @TableField("idempotent_key")
    private Long idempotentKey;

    @TableField("api_code")
    private String apiCode;

    private String tag;

    @TableField("is_finished")
    private Integer isFinished;

    private String extend;

    @TableField("create_date")
    private Integer createDate;
}

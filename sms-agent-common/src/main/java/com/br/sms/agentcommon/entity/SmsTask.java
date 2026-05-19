package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 短信任务表 (sms_task)
 *
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_task")
public class SmsTask extends BaseEntity {

    /**
     * 商户ID（apicode）
     */
    private String apiCode;

    /**
     * 策略ID
     */
    private Long strategyId;

    /**
     * 任务名称
     */
    private String taskName;

    /**
     * 来源（1：sms-agent，2：outbound-api），见 {@link com.br.sms.agentcommon.common.enums.SmsTaskSourceEnum}
     */
    private Integer source;

    /**
     * 任务类型（1-实时，2-定时）
     */
    private Integer taskType;

    /**
     * 任务开始时间
     */
    private LocalDateTime startTime;

    /**
     * 任务截止时间
     */
    private LocalDateTime endTime;

    /**
     * 任务状态（1-未启动，2-运行中，3-已完成，4-执行失败，5-已总结摘要）
     */
    private Integer status;

    /**
     * 备注
     */
    private String remark;

    /**
     * 总案件数
     */
    private Long totalCases;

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

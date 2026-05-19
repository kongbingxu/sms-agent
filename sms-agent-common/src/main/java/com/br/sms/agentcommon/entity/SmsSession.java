package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 会话表
 * 
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_session")
public class SmsSession extends BaseEntity {

    /**
     * 任务ID
     */
    private Long taskId;

    /**
     * 案件ID
     */
    private Long caseId;

    /**
     * 商户ID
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
     * 案件状态（1-待回复，2-交互中，3-触达失败，4-手动终止，5-发送失败）
     */
    private Integer status;

    /**
     * 首次请求ID
     */
    private String firstRequestId;

    /**
     * 末次请求ID
     */
    private String lastRequestId;

    /**
     * 初次触达时间
     */
    private LocalDateTime firstReachTime;

    /**
     * 最后交互时间
     */
    private LocalDateTime lastInteractionTime;

    /**
     * 短信回调（1-是，0-否）
     */
    private Integer callBack;

    /**
     * 会话摘要（AI生成）
     */
    private String summary;

    /**
     * 提取信息（JSON格式，如：{customer_name, amount, overdue_days等}）
     */
    private String extract;

    /**
     * 黑名单类型
     */
    private Integer blacklistType;

    /**
     * 扩展字段
     */
    private String extend;
}

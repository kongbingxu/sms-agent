package com.br.sms.agentcommon.dto;

import lombok.Data;

import java.util.Date;

/**
 * 交互短信明细分页联表查询结果 DTO（sms_case left join sms_session/sms_task/sms_strategy）
 */
@Data
public class SmsDetailJoinDTO {
    private Long caseId;
    private Long sessionId;
    private String apiCode;
    private String taskName;
    private Long taskId;
    /** 任务状态（1-未启动，2-运行中，3-已完成，4-执行失败） */
    private Integer taskStatus;
    private String strategyName;
    private String caseNo;
    private String phone;
    /** 手机号加密方式：plain / md5 / sha256 */
    private String encrypt;
    /** 案件状态（以会话为准，无会话以案件为准） */
    private Integer status;
    /** 交互轮数：按 sessionId + message_type=2 在 sms_message 中按 request_id 计数 */
    private Integer interactionRounds;
    /** 短信回调 1-是 2-否 */
    private Integer callBack;
    private String summary;
    private String extract;
    private Date firstReachTime;
    private Date lastInteractionTime;
    private String telOpt;
    private String province;
    private String regLocation;
    private Integer blacklistType;
}

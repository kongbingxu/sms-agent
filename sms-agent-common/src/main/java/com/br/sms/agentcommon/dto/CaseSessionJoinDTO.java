package com.br.sms.agentcommon.dto;

import lombok.Data;

import java.util.Date;

/**
 * 案件表 left join 会话表 分页查询结果 DTO
 */
@Data
public class CaseSessionJoinDTO {
    private Long caseId;
    private String apiCode;
    private String caseNo;
    private String phone;
    private String encrypt;
    private String telOpt;
    private String province;
    private String regLocation;
    private Date caseCreateTime;
    private Long sessionId;
    private Integer status;
    private Date firstReachTime;
    private Date lastInteractionTime;
    /** 交互轮数：按 sessionId + message_type=2 在 sms_message 中按 request_id 分组计数 */
    private Integer interactionRounds;
    private String summary;
    private String extract;
}

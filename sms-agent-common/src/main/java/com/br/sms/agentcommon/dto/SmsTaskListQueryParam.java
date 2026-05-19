package com.br.sms.agentcommon.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 短信任务列表查询条件（供 Mapper 分页查询使用）
 */
@Data
public class SmsTaskListQueryParam {

    private Long taskId;
    private String apiCode;
    private Long strategyId;
    private String taskName;
    private Integer source;
    private Integer taskType;
    private Integer status;
    private LocalDateTime createTimeStart;
    private LocalDateTime createTimeEnd;
    private LocalDateTime endTimeStart;
    private LocalDateTime endTimeEnd;
}

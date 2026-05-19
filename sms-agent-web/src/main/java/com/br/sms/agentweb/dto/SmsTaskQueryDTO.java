package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 短信任务查询DTO
 *
 * @author Generated
 */
@Schema(description = "短信任务列表查询：任务ID、商户、策略、任务名称/类型/状态、时间范围、分页")
@Data
public class SmsTaskQueryDTO {

    @Schema(description = "任务ID，精确筛选")
    private Long taskId;

    @Schema(description = "商户ID")
    private String apiCode;

    @Schema(description = "策略ID")
    private Long strategyId;

    @Schema(description = "任务名称，模糊查询")
    private String taskName;

    @Schema(description = "任务来源，1-sms-agent 2-outbound-api")
    private Integer source;

    @Schema(description = "任务类型，1-实时 2-定时")
    private Integer taskType;

    @Schema(description = "任务状态，1-未启动 2-运行中 3-已完成 4-执行失败")
    private Integer status;

    @Schema(description = "创建时间起")
    private LocalDateTime createTimeStart;

    @Schema(description = "创建时间止")
    private LocalDateTime createTimeEnd;

    @Schema(description = "任务截止时间起")
    private LocalDateTime endTimeStart;

    @Schema(description = "任务截止时间止")
    private LocalDateTime endTimeEnd;

    @Schema(description = "当前页码")
    private Long current = 1L;

    @Schema(description = "每页大小")
    private Long size = 10L;
}

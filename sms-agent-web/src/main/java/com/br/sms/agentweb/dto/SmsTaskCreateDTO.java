package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 短信任务创建DTO
 *
 * @author Generated
 */
@Schema(description = "短信任务创建/修改入参：商户、策略、任务名称、类型、开始/截止时间、备注")
@Data
public class SmsTaskCreateDTO {

    @Schema(description = "商户ID api_code")
    @NotBlank(message = "商户ID不能为空")
    private String apiCode;

    @Schema(description = "策略ID")
    @NotNull(message = "策略ID不能为空")
    private Long strategyId;

    @Schema(description = "任务名称")
    @NotBlank(message = "任务名称不能为空")
    private String taskName;

    @Schema(description = "任务类型，1-实时 2-定时")
    @NotNull(message = "任务类型不能为空")
    private Integer taskType;

    @Schema(description = "任务开始时间")
    private LocalDateTime startTime;

    @Schema(description = "任务截止时间")
    @NotNull(message = "任务截止时间不能为空")
    private LocalDateTime endTime;

    @Schema(description = "备注")
    private String remark;
}

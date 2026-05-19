package com.br.sms.agentweb.dto.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 外呼开放接口：创建短信任务请求体
 */
@Schema(description = "外呼侧创建短信任务入参")
@Data
public class OutboundOpenTaskCreateRequest {

    @Schema(description = "商户 api_code")
    @NotBlank(message = "apiCode不能为空")
    private String apiCode;

    @Schema(description = "策略 ID")
    @NotBlank(message = "strategyId不能为空")
    private String strategyId;

    @Schema(description = "任务名称")
    @NotBlank(message = "taskName不能为空")
    private String taskName;

    @Schema(description = "关联外呼任务名称")
    private String outboundTaskName;

    @Schema(description = "关联外呼任务 id")
    private String outboundTaskId;

    @Schema(description = "截止时间，yyyy-MM-dd HH:mm:ss")
    @NotBlank(message = "endTime不能为空")
    private String endTime;
}

package com.br.sms.agentweb.dto.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 外呼开放接口：创建短信任务响应 data
 */
@Schema(description = "创建任务成功后的任务摘要")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OutboundOpenTaskCreateResponse {

    @Schema(description = "任务主键，下游导入案件时使用")
    private String id;

    @Schema(description = "商户 api_code")
    private String apiCode;

    @Schema(description = "任务名称")
    private String taskName;
}

package com.br.sms.agentweb.dto.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 外呼开放接口：查询任务状态响应 data
 */
@Schema(description = "任务状态")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OutboundOpenTaskStatusVO {

    @Schema(description = "任务 ID")
    private String taskId;

    @Schema(description = "任务状态：1 未启动 2 运行中 3 已完成 4 执行失败 5 已总结摘要；不存在为 null")
    private Integer taskStatus;

    @Schema(description = "是否可用（状态为 1 或 2 时为 true）")
    private Boolean available;

    @Schema(description = "说明文案")
    private String message;
}

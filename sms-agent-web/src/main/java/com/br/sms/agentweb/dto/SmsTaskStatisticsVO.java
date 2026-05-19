package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 任务实时状态统计视图对象
 *
 * @author Generated
 */
@Schema(description = "任务实时统计：任务详情、成功案件数、总案件数、触达成功率、回复用户数、发送消息数")
@Data
public class SmsTaskStatisticsVO {

    @Schema(description = "任务详情")
    private SmsTaskVO taskDetail;

    @Schema(description = "处理成功的案件数量")
    private Long successCaseCount;

    @Schema(description = "总案件数")
    private Long totalCases;

    @Schema(description = "触达成功率 = 成功数量/总案件数")
    private BigDecimal reachSuccessRate;

    @Schema(description = "回复用户数")
    private Long sessionInteractingEndedCount;

    @Schema(description = "消息数量，类型为发送")
    private Long sendMessageCount;
}

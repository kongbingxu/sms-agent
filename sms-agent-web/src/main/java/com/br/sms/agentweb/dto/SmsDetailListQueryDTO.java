package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 交互短信明细列表查询 DTO（GET /api/v1/sessions，跨任务、按商户等全局筛选）
 * 与规则 1.2 筛选项一致。
 */
@Schema(description = "交互短信明细列表查询：商户、任务、策略、时间范围、案件编号/电话/状态、分页等")
@Data
public class SmsDetailListQueryDTO {

    @Schema(description = "商户 api_code")
    private String apiCode;

    @Schema(description = "任务 ID")
    private Long taskId;
    @Schema(description = "任务名称，模糊匹配")
    private String taskName;
    @Schema(description = "策略 ID")
    private Long strategyId;
    @Schema(description = "策略名称，模糊匹配")
    private String strategyName;
    @Schema(description = "查询日期起，初次触达时间范围开始")
    private LocalDateTime startTime;
    @Schema(description = "查询日期止，初次触达时间范围结束")
    private LocalDateTime endTime;
    @Schema(description = "案件编号，精确匹配")
    private String caseNo;
    @Schema(description = "联系电话，精确匹配")
    private String phone;
    @Schema(description = "案件状态")
    private Integer status;
    @Schema(description = "运营商")
    private String operator;
    @Schema(description = "归属地，模糊匹配")
    private String regLocation;
    @Schema(description = "黑名单类型")
    private Integer blacklistType;

    @Schema(description = "当前页码")
    private Long current = 1L;
    @Schema(description = "每页条数")
    private Long size = 10L;
}

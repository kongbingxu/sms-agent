package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话查询 DTO（支持会话列表与交互短信明细列表两种模式）
 * <p>当 apiCode 有值且 taskId 为空时，按交互短信明细列表（跨任务）查询，返回 SmsDetailListVO 分页；否则按会话列表查询，返回 SessionVO 分页。</p>
 */
@Schema(description = "会话查询：taskId、apiCode、phone、案件状态、分页；或交互明细筛选项 strategyId、时间、案件号/电话、运营商、归属地、黑名单")
@Data
public class SessionQueryDTO {

    @Schema(description = "任务ID")
    private Long taskId;
    @Schema(description = "商户ID")
    private String apiCode;
    @Schema(description = "联系电话")
    private String phone;
    @Schema(description = "案件状态")
    private Integer status;
    @Schema(description = "当前页码")
    private Long current = 1L;
    @Schema(description = "每页大小")
    private Long size = 10L;

    @Schema(description = "策略ID，交互短信明细列表筛选项")
    private Long strategyId;
    @Schema(description = "查询日期起，初次触达时间")
    private LocalDateTime startTime;
    @Schema(description = "查询日期止")
    private LocalDateTime endTime;
    @Schema(description = "案件编号或电话")
    private String caseNoOrPhone;
    @Schema(description = "运营商")
    private String operator;
    @Schema(description = "归属地")
    private String attribution;
    @Schema(description = "黑名单类型")
    private Integer blacklistType;
}

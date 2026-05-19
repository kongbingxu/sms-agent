package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 交互短信明细列表项 VO，与规则 1.3 一致。
 * 联系电话脱敏、任务状态取自任务表、策略名称取自策略表。
 */
@Schema(description = "交互短信明细列表项：商户、任务、案件、联系电话脱敏、状态、交互轮数、时间等")
@Data
public class SmsDetailListVO {

    @Schema(description = "商户 api_code")
    private String apiCode;
    @Schema(description = "任务名称")
    private String taskName;
    @Schema(description = "案件编号")
    private String caseNo;
    @Schema(description = "联系电话脱敏，如 138****8888")
    private String phoneMasked;
    @Schema(description = "手机号加密方式：plain / md5 / sha256")
    private String encrypt;
    @Schema(description = "短信交互策略名称")
    private String strategyName;
    @Schema(description = "案件状态")
    private Integer status;
    @Schema(description = "任务状态，1-未启动 2-运行中 3-已完成 4-执行失败")
    private Integer taskStatus;
    @Schema(description = "交互轮数")
    private Integer interactionRounds;
    @Schema(description = "短信回调，1-是 2-否")
    private Integer smsCallback;
    @Schema(description = "会话摘要")
    private String sessionSummary;
    @Schema(description = "提取信息")
    private String extractInfo;
    @Schema(description = "首次触达时间")
    private LocalDateTime firstReachTime;
    @Schema(description = "最近交互时间")
    private LocalDateTime lastInteractionTime;
    @Schema(description = "运营商")
    private String operator;
    @Schema(description = "归属地")
    private String regLocation;
    @Schema(description = "黑名单类型")
    private Integer blacklistType;

    @Schema(description = "会话ID，供前端跳转详情")
    private Long sessionId;
    @Schema(description = "案件ID，供前端跳转详情")
    private Long caseId;
}

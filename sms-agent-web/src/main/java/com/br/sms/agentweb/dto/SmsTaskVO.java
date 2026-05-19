package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 短信任务视图对象
 *
 * @author Generated
 */
@Schema(description = "短信任务：主键、商户、策略、任务名称/类型/状态、开始/截止时间、总案件数等")
@Data
public class SmsTaskVO {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "商户ID api_code")
    private String apiCode;

    @Schema(description = "策略ID")
    private Long strategyId;

    @Schema(description = "策略名称，关联策略表")
    private String strategyName;

    @Schema(description = "关联配置编码，策略编号 strategy_code")
    private String strategyCode;

    @Schema(description = "创建者/发布人")
    private String creator;

    @Schema(description = "任务名称")
    private String taskName;

    @Schema(description = "任务来源，1-sms-agent 2-outbound-api")
    private Integer source;

    @Schema(description = "任务类型，1-实时 2-定时")
    private Integer taskType;

    @Schema(description = "任务开始时间")
    private LocalDateTime startTime;

    @Schema(description = "任务截止时间")
    private LocalDateTime endTime;

    @Schema(description = "任务状态，1-未启动 2-运行中 3-已完成 4-执行失败")
    private Integer status;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "总案件数")
    private Long totalCases;

    @Schema(description = "成功触达数")
    private Long successCaseCount;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "触达短信模板ID（首次触达使用的引擎模板ID）")
    private Long reachTemplateId;

    @Schema(description = "触达模板名称")
    private String reachTemplateName;
}

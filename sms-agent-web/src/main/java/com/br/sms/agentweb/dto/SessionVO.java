package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话视图对象
 *
 * @author Generated
 */
@Schema(description = "会话：主键、任务、商户、手机号、案件编号/状态、请求ID、触达/交互时间、轮数、摘要等")
@Data
public class SessionVO {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "商户ID api_code")
    private String apiCode;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "案件编号")
    private String caseNo;

    @Schema(description = "案件状态，1-交互中 2-待回复 3-任务到期 4-触达失败")
    private Integer status;

    @Schema(description = "首次请求ID")
    private String firstRequestId;

    @Schema(description = "末次请求ID")
    private String lastRequestId;

    @Schema(description = "初次触达时间")
    private LocalDateTime firstReachTime;

    @Schema(description = "最后交互时间")
    private LocalDateTime lastInteractionTime;

    @Schema(description = "交互轮数")
    private Integer interactionRounds;

    @Schema(description = "短信回调，1-是 0-否")
    private Integer callBack;

    @Schema(description = "会话摘要，AI生成")
    private String summary;

    @Schema(description = "提取信息 JSON")
    private String extract;

    @Schema(description = "黑名单类型")
    private Integer blacklistType;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}

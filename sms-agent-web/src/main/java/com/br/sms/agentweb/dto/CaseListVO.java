package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 案件管理列表项 VO
 *
 * @author Generated
 */
@Schema(description = "案件列表项：案件ID、会话ID、案件编号、电话脱敏、状态、交互轮数、时间、摘要等")
@Data
public class CaseListVO {

    @Schema(description = "案件ID")
    private Long caseId;

    @Schema(description = "API编码/商户编码")
    private String apiCode;

    @Schema(description = "会话ID，用于明细等操作")
    private Long sessionId;

    @Schema(description = "案件编号")
    private String caseNo;

    @Schema(description = "联系电话脱敏，如 189****2886")
    private String phoneMasked;

    @Schema(description = "案件状态，0-待处理 1-待回复 2-交互中 3-触达失败 4-手动终止 10-数据异常 11-处理完成")
    private Integer status;

    @Schema(description = "加密方式")
    private String encrypt;

    @Schema(description = "运营商")
    private String telOpt;

    @Schema(description = "省份")
    private String province;

    @Schema(description = "归属地")
    private String regLocation;

    @Schema(description = "交互轮数")
    private Integer interactionRounds;

    @Schema(description = "首次触达时间")
    private LocalDateTime firstReachTime;

    @Schema(description = "最近交互时间")
    private LocalDateTime lastInteractionTime;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "会话摘要，AI生成")
    private String sessionSummary;

    @Schema(description = "提取信息 JSON")
    private String extractInfo;
}

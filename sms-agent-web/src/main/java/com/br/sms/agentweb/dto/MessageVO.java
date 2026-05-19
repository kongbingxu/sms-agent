package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 消息视图对象
 *
 * @author Generated
 */
@Schema(description = "消息：主键、商户、手机号、任务/会话、请求ID、类型、内容、模板、发送状态、时间等")
@Data
public class MessageVO {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "商户ID api_code")
    private String apiCode;

    @Schema(description = "手机号")
    private String phone;

    @Schema(description = "任务ID")
    private Long taskId;

    @Schema(description = "会话ID")
    private Long sessionId;

    @Schema(description = "请求ID")
    private String requestId;

    @Schema(description = "消息类型，1-发送/系统 2-接收/用户")
    private Integer messageType;

    @Schema(description = "消息内容")
    private String content;

    @Schema(description = "模板ID（短信引擎 engine_template_id）")
    private Long engineTemplateId;

    @Schema(description = "AI决策思考过程 JSON")
    private String llmThought;

    @Schema(description = "发送状态（0-待发送，1-发送成功，2-触达成功，3-发送失败，4-触达失败）")
    private Integer sendStatus;

    @Schema(description = "发送时间")
    private LocalDateTime sendTime;

    @Schema(description = "接收时间")
    private LocalDateTime receiveTime;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}

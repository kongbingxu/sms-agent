package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 会话详情页聚合 VO（会话 + 消息列表）
 */
@Schema(description = "会话详情页：会话信息 + 消息列表")
@Data
public class SessionDetailPageVO {
    @Schema(description = "会话信息")
    private SessionVO session;
    @Schema(description = "消息列表")
    private List<MessageVO> messages;
}

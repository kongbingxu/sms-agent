package com.br.sms.agentcommon.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 供 LLM 使用的单条对话消息（客户回复 chat_history、对话摘要等统一使用）。
 * role：r=机器人/我方发送，c=客户/用户回复。
 *
 * @author Generated
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageForLlm {

    /**
     * 角色：r=机器人/我方发送(message_type=1)，c=客户/用户回复(message_type=2)
     */
    private String role;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 消息时间戳（毫秒），来源为消息表 create_time 转毫秒
     */
    private Long timestamp;

    /** 兼容旧用法：仅 role + content */
    public ChatMessageForLlm(String role, String content) {
        this.role = role;
        this.content = content;
        this.timestamp = null;
    }
}

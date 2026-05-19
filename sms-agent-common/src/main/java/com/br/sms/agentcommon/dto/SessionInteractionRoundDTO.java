package com.br.sms.agentcommon.dto;

import lombok.Data;

/**
 * 会话交互轮次聚合结果
 */
@Data
public class SessionInteractionRoundDTO {
    private Long sessionId;
    private Integer interactionRounds;
}

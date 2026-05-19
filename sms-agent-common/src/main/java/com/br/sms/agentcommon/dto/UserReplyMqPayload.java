package com.br.sms.agentcommon.dto;

import lombok.Data;

/**
 * 用户回复延时 MQ 消息体（JSON），仅含接收消息主键。
 */
@Data
public class UserReplyMqPayload {

    /**
     * 接收消息主键（锚点）
     */
    private Long messageId;

    /**
     * 业务幂等键（雪花算法生成，全局唯一，与 {@link #messageId} 独立）
     */
    private Long idempotentKey;
}

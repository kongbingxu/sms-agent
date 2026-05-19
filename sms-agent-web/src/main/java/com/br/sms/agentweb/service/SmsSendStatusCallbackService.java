package com.br.sms.agentweb.service;

import com.br.sms.agentweb.dto.SendStatusCallbackDTO;

/**
 * 发送状态回调服务（短信引擎回调）
 *
 * @author Generated
 */
public interface SmsSendStatusCallbackService {

    /**
     * 处理发送状态回调：根据 requestId 查消息，按触达结果更新 send_status 与 session.case_status
     */
    void processSendStatusCallback(SendStatusCallbackDTO dto);
}

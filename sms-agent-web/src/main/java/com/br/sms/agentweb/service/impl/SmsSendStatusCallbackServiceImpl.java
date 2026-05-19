package com.br.sms.agentweb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.br.sms.agentcommon.common.enums.MessageTypeEnum;
import com.br.sms.agentcommon.common.enums.SendStatusEnum;
import com.br.sms.agentcommon.common.enums.SessionStatusEnum;
import com.br.sms.agentcommon.entity.SmsMessage;
import com.br.sms.agentcommon.entity.SmsSession;
import com.br.sms.agentcommon.mapper.SmsMessageMapper;
import com.br.sms.agentcommon.mapper.SmsSessionMapper;
import com.br.sms.agentcommon.util.JsonUtil;
import com.br.sms.agentweb.dto.SendStatusCallbackDTO;
import com.br.sms.agentweb.service.SmsSendStatusCallbackService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 发送状态回调服务实现：查 message、判断触达结果、更新 message.send_status；失败时更新 session.case_status
 *
 * @author Generated
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsSendStatusCallbackServiceImpl implements SmsSendStatusCallbackService {

    /** 渠道发送成功 */
    private static final String SEND_CHANNEL_OK = "OK";
    /** 用户接收成功 */
    private static final String SEND_USER_SUCCESS = "Success";

    private final SmsMessageMapper messageMapper;
    private final SmsSessionMapper sessionMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processSendStatusCallback(SendStatusCallbackDTO dto) {
        LambdaQueryWrapper<SmsMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SmsMessage::getRequestId, dto.getRequestId())
                .eq(SmsMessage::getMessageType, MessageTypeEnum.SEND.getCode());
        SmsMessage message = messageMapper.selectOne(wrapper);

        if (message == null) {
            log.warn("未找到对应的消息记录，requestId: {}", dto.getRequestId());
            return;
        }

        String sendUserResult = dto.getNotifyReport() != null ? dto.getNotifyReport().getSendUserResult() : null;
        boolean success = isReachSuccess(dto.getSendChannelResult(), sendUserResult);

        message.setSendStatus(success ? SendStatusEnum.REACH_SUCCESS.getCode() : SendStatusEnum.REACH_FAILED.getCode());
        message.setCallbackResult(JsonUtil.toJson(dto));
        message.setUpdateTime(LocalDateTime.now());
        messageMapper.updateById(message);

        if (message.getSessionId() != null && !success) {
            SmsSession session = sessionMapper.selectById(message.getSessionId());
            if (session != null) {
                session.setStatus(SessionStatusEnum.REACH_FAILED.getCode());
                session.setUpdateTime(LocalDateTime.now());
                sessionMapper.updateById(session);
            }
        }
    }

    /**
     * 触达成功：sendChannelResult=OK 且 sendUserResult=Success
     */
    private boolean isReachSuccess(String sendChannelResult, String sendUserResult) {
        return Objects.equals(SEND_CHANNEL_OK, sendChannelResult)
                && Objects.equals(SEND_USER_SUCCESS, sendUserResult);
    }
}

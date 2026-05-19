package com.br.sms.agentcommon.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.br.sms.agentcommon.common.enums.MessageTypeEnum;
import com.br.sms.agentcommon.dto.ChatMessageForLlm;
import com.br.sms.agentcommon.entity.SmsMessage;
import com.br.sms.agentcommon.mapper.SmsMessageMapper;
import com.br.sms.agentcommon.service.SessionMessageForLlmService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 在一个方法内完成：按 session 查库、create_time 升序、可选 message_type 过滤、映射为 r/c。
 */
@Service
@RequiredArgsConstructor
public class SessionMessageForLlmServiceImpl implements SessionMessageForLlmService {

    private static final String ROLE_SEND = "r";
    private static final String ROLE_RECEIVE = "c";

    private final SmsMessageMapper messageMapper;

    @Override
    public List<ChatMessageForLlm> listMessagesForLlm(Long sessionId, Set<Integer> messageTypeFilter) {
        if (sessionId == null) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<SmsMessage> w = new LambdaQueryWrapper<SmsMessage>()
                .eq(SmsMessage::getSessionId, sessionId)
                .eq(SmsMessage::getIsDelete, 0)
                .orderByAsc(SmsMessage::getCreateTime);
        if (messageTypeFilter != null && !messageTypeFilter.isEmpty()) {
            w.in(SmsMessage::getMessageType, messageTypeFilter);
        }
        List<SmsMessage> messages = messageMapper.selectList(w);
        if (messages == null || messages.isEmpty()) {
            return Collections.emptyList();
        }
        return messages.stream()
                .map(this::toChatMessageForLlm)
                .collect(Collectors.toList());
    }

    private ChatMessageForLlm toChatMessageForLlm(SmsMessage m) {
        String role = MessageTypeEnum.SEND.getCode().equals(m.getMessageType()) ? ROLE_SEND : ROLE_RECEIVE;
        String content = m.getContent() != null ? m.getContent() : "";
        Long timestamp = m.getCreateTime() == null ? null
                : m.getCreateTime().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        return new ChatMessageForLlm(role, content, timestamp);
    }
}

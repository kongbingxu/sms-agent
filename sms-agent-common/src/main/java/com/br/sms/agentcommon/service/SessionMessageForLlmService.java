package com.br.sms.agentcommon.service;

import com.br.sms.agentcommon.dto.ChatMessageForLlm;

import java.util.List;
import java.util.Set;

/**
 * 按会话查询消息并组装为供 LLM 使用的规范列表（查库+排序+role 映射 r/c 统一由此维护）。
 *
 * @author Generated
 */
public interface SessionMessageForLlmService {

    /**
     * 按 session 查消息，按 create_time 升序，转为 r/c 角色列表。
     *
     * @param sessionId         会话ID
     * @param messageTypeFilter 可为 null 或 empty 表示不过滤；传 1,2 表示仅发送与接收
     * @return 规范列表，role 为 r(发送) 或 c(接收)
     */
    List<ChatMessageForLlm> listMessagesForLlm(Long sessionId, Set<Integer> messageTypeFilter);
}

package com.br.sms.agentweb.service;

import com.br.sms.agentcommon.common.PageResult;
import com.br.sms.agentweb.dto.DecisionTraceVO;
import com.br.sms.agentweb.dto.SessionDetailPageVO;
import com.br.sms.agentweb.dto.SmsDetailListQueryDTO;
import com.br.sms.agentweb.dto.SmsDetailListVO;

/**
 * 会话服务接口
 * 
 * @author Generated
 */
public interface SessionService {

    /**
     * 交互短信明细列表
     */
    PageResult<SmsDetailListVO> listDetail(SmsDetailListQueryDTO queryDTO);

    /**
     * 查询会话详情页聚合（会话 + 消息列表）
     */
    SessionDetailPageVO getById(Long sessionId);

    /**
     * 查询单条系统消息的决策溯源详情
     */
    DecisionTraceVO getDecisionTrace(Long messageId);
}

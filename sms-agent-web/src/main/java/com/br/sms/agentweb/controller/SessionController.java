package com.br.sms.agentweb.controller;

import com.br.sms.agentcommon.common.ApiResult;
import com.br.sms.agentcommon.common.PageResult;
import com.br.sms.agentcommon.common.enums.ServiceResultEnum;
import com.br.sms.agentweb.dto.DecisionTraceVO;
import com.br.sms.agentweb.dto.SessionDetailPageVO;
import com.br.sms.agentweb.dto.SmsDetailListQueryDTO;
import com.br.sms.agentcommon.mysqlInterceptor.AddDataAuthBusiness;
import com.br.sms.agentweb.service.SessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 会话控制器：交互短信明细列表（跨任务）、会话详情页、决策溯源
 */
@Tag(name = "会话", description = "交互短信明细列表、会话详情、决策溯源")
@RestController
@RequestMapping("/api/v1/sessions")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;

    /**
     * 交互短信明细列表
     */
    @Operation(summary = "交互短信明细列表", description = "跨任务分页查询交互短信明细")
    @AddDataAuthBusiness
    @GetMapping
    public ApiResult<PageResult<?>> list(SmsDetailListQueryDTO queryDTO) {
        return ApiResult.success(sessionService.listDetail(queryDTO));
    }

    /**
     * 查询会话详情页聚合（会话 + 消息列表）
     */
    @Operation(summary = "查询会话详情", description = "根据会话ID查询会话详情及消息列表")
    @GetMapping("/{sessionId}")
    public ApiResult<SessionDetailPageVO> getById(@PathVariable("sessionId") Long sessionId) {
        return ApiResult.success(sessionService.getById(sessionId));
    }

    /**
     * 查询单条系统消息的决策溯源详情
     */
    @Operation(summary = "决策溯源", description = "根据消息ID查询单条系统消息的决策溯源详情")
    @GetMapping("/messages/{messageId}/decision-trace")
    public ApiResult<DecisionTraceVO> getDecisionTrace(@PathVariable("messageId") Long messageId) {
        DecisionTraceVO vo = sessionService.getDecisionTrace(messageId);
        return ApiResult.success(vo);
    }
}

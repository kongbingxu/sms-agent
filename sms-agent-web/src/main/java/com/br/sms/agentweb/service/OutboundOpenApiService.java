package com.br.sms.agentweb.service;

import com.br.sms.agentweb.dto.outbound.OutboundEffectiveStrategyOptionVO;
import com.br.sms.agentweb.dto.outbound.OutboundOpenCaseImportRequest;
import com.br.sms.agentweb.dto.outbound.OutboundOpenTaskCreateRequest;
import com.br.sms.agentweb.dto.outbound.OutboundOpenTaskCreateResponse;
import com.br.sms.agentweb.dto.outbound.OutboundOpenTaskStatusVO;

import java.util.List;

/**
 * 外呼开放接口业务（无控制台用户上下文）。
 */
public interface OutboundOpenApiService {

    List<OutboundEffectiveStrategyOptionVO> listEffectiveStrategies(String apiCode);

    OutboundOpenTaskCreateResponse createTask(OutboundOpenTaskCreateRequest request);

    OutboundOpenTaskStatusVO getTaskStatus(String taskId, String apiCode);

    void importCases(OutboundOpenCaseImportRequest request);
}

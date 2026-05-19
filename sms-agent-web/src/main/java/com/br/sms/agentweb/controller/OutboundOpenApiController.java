package com.br.sms.agentweb.controller;

import com.br.sms.agentcommon.common.ApiResult;
import com.br.sms.agentweb.dto.outbound.OutboundEffectiveStrategyOptionVO;
import com.br.sms.agentweb.dto.outbound.OutboundOpenCaseImportRequest;
import com.br.sms.agentweb.dto.outbound.OutboundOpenTaskCreateRequest;
import com.br.sms.agentweb.dto.outbound.OutboundOpenTaskCreateResponse;
import com.br.sms.agentweb.dto.outbound.OutboundOpenTaskStatusVO;
import com.br.sms.agentweb.service.OutboundOpenApiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 外呼开放接口：供下游外呼系统调用。无需 session、无控制台数据权限切面。
 */
@Tag(name = "外呼开放接口", description = "下游外呼接入；/api/outbound/v1；无 session")
@RestController
@RequestMapping("/api/outbound/v1")
@RequiredArgsConstructor
public class OutboundOpenApiController {

    private final OutboundOpenApiService outboundOpenApiService;

    @Operation(summary = "查询有效策略列表", description = "GET /strategies：按 apiCode 返回有效策略")
    @GetMapping("/strategies")
    public ApiResult<List<OutboundEffectiveStrategyOptionVO>> listEffectiveStrategies(
            @RequestParam("apiCode") String apiCode) {
        if (!StringUtils.hasText(apiCode)) {
            return ApiResult.fail("100003", "apiCode不能为空");
        }
        List<OutboundEffectiveStrategyOptionVO> list = outboundOpenApiService.listEffectiveStrategies(apiCode.trim());
        return ApiResult.success(list);
    }

    @Operation(summary = "创建短信任务", description = "POST /tasks：外呼侧创建任务")
    @PostMapping("/tasks")
    public ApiResult<OutboundOpenTaskCreateResponse> createSmsTask(
            @Valid @RequestBody OutboundOpenTaskCreateRequest request) {
        OutboundOpenTaskCreateResponse data = outboundOpenApiService.createTask(request);
        return ApiResult.success(data);
    }

    @Operation(summary = "查询任务状态", description = "GET /tasks/status?taskId=&apiCode=；按主键查 sms_task")
    @GetMapping("/tasks/status")
    public ApiResult<OutboundOpenTaskStatusVO> getTaskStatus(
            @RequestParam("taskId") String taskId,
            @RequestParam(value = "apiCode", required = false) String apiCode) {
        if (!StringUtils.hasText(taskId)) {
            return ApiResult.fail("100003", "taskId不能为空");
        }
        OutboundOpenTaskStatusVO data = outboundOpenApiService.getTaskStatus(taskId.trim(),
                apiCode != null ? apiCode.trim() : null);
        return ApiResult.success(data);
    }

    @Operation(summary = "批量导入案件",
            description = "POST /cases：taskId + caseList，encrypt 固定 log；同 task 下 requestId 幂等（本批重复或库内已存在则跳过，仍返回成功）")
    @PostMapping("/cases")
    public ApiResult<Void> uploadCases(@Valid @RequestBody OutboundOpenCaseImportRequest request) {
        outboundOpenApiService.importCases(request);
        return ApiResult.success();
    }
}

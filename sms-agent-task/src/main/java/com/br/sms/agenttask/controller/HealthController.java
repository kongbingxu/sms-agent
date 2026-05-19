package com.br.sms.agenttask.controller;

import com.br.sms.agentcommon.common.ApiResult;
import com.br.sms.agenttask.service.TemplateSyncService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.Map;

/**
 * Health Check Controller
 *
 * @author Generated
 */
@Tag(name = "健康检查", description = "任务服务健康检查")
@RestController
@RequestMapping("/api")
public class HealthController {

    @Operation(summary = "健康检查", description = "返回服务状态 UP 及服务名 sms-agent-task")
    @GetMapping("/health")
    public ApiResult<Map<String, Object>> health() {
        Map<String, Object> result = new HashMap<>();
        result.put("status", "UP");
        result.put("service", "sms-agent-task");
        return ApiResult.success(result);
    }
}

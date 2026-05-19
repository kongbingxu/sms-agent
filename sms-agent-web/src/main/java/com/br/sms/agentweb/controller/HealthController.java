package com.br.sms.agentweb.controller;

import com.br.sms.agentcommon.common.ApiResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * Health Check Controller（统一使用 ApiResult 包装）
 *
 * @author Generated
 */
@Tag(name = "健康检查", description = "服务健康检查")
@RestController
@RequestMapping("/api")
public class HealthController {

    @Operation(summary = "健康检查", description = "返回服务状态 UP 及服务名 sms-agent-web")
    @GetMapping("/health")
    public ApiResult<Map<String, Object>> health() {
        Map<String, Object> data = new HashMap<>();
        data.put("status", "UP");
        data.put("service", "sms-agent-web");
        return ApiResult.success(data);
    }
}

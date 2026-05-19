package com.br.sms.agentweb.controller;

import com.br.sms.agentcommon.common.ApiResult;
import com.br.sms.agentweb.dto.DefaultConfigBatchUpdateDTO;
import com.br.sms.agentweb.dto.DefaultConfigVO;
import com.br.sms.agentweb.service.DefaultConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 默认配置控制器（sms_agent_default_config：AI 默认提示词等）
 */
@Tag(name = "默认配置", description = "默认配置列表查询与按 key 批量更新 value（不可新增键）")
@RestController
@RequestMapping("/api/v1/default-config")
@RequiredArgsConstructor
public class DefaultConfigController {

    private final DefaultConfigService defaultConfigService;

    /**
     * 查询默认配置列表（逻辑删除 is_delete=0）
     */
    @Operation(summary = "查询默认配置列表", description = "返回全部未删除配置，按 key 升序")
    @GetMapping
    public ApiResult<List<DefaultConfigVO>> list() {
        return ApiResult.success(defaultConfigService.list());
    }

    /**
     * 按 key 批量更新 value（key 须已存在，不允许插入新 key）
     */
    @Operation(summary = "按 key 批量更新默认配置", description = "仅更新 value；items 中 key 重复或不存在时失败")
    @PutMapping
    public ApiResult<List<DefaultConfigVO>> batchUpdate(@Valid @RequestBody DefaultConfigBatchUpdateDTO dto) {
        return ApiResult.success(defaultConfigService.batchUpdateByKey(dto));
    }
}

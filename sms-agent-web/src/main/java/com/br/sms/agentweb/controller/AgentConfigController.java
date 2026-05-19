package com.br.sms.agentweb.controller;

import com.br.sms.agentcommon.common.ApiResult;
import com.br.sms.agentcommon.common.enums.ServiceResultEnum;
import com.br.sms.agentweb.dto.AgentConfigDTO;
import com.br.sms.agentweb.dto.AgentConfigLoadVO;
import com.br.sms.agentweb.dto.AgentConfigSnapshotVO;
import com.br.sms.agentweb.dto.RuleGenerateDTO;
import com.br.sms.agentweb.dto.SandboxTestDTO;
import com.br.sms.agentcommon.llm.dto.LlmDecisionResponse;
import com.br.sms.agentweb.dto.AiTagRequestDTO;
import com.br.sms.agentweb.dto.AiTagResultVO;
import com.br.sms.agentweb.service.AgentConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Agent编排控制器
 *
 * @author Generated
 */
@Tag(name = "Agent编排", description = "Agent 编排配置的加载、保存、规则生成、AI 打标、调试沙箱")
@RestController
@RequestMapping("/api/v1/agent-config")
@RequiredArgsConstructor
public class AgentConfigController {

    private final AgentConfigService agentConfigService;

    @Operation(summary = "按策略ID加载编排", description = "按策略ID加载编排配置；新建策略（无 agent_config_id）时返回默认编排数据与模板列表，已保存编排时返回编排表数据。")
    @GetMapping("/load")
    public ApiResult<AgentConfigLoadVO> loadByStrategyId(@RequestParam Long strategyId) {
        AgentConfigLoadVO vo = agentConfigService.loadByStrategyId(strategyId);
        if (vo == null) {
            return ApiResult.fail(ServiceResultEnum.FAIL.getCode(), "策略不存在");
        }
        return ApiResult.success(vo);
    }

    @Operation(summary = "保存Agent编排配置", description = "保存编排配置，含 bindings 全量替换、回写策略表")
    @PostMapping
    public ApiResult<AgentConfigDTO> save(@Valid @RequestBody AgentConfigDTO configDTO) {
        try {
            AgentConfigDTO result = agentConfigService.save(configDTO);
            return ApiResult.success(result);
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(ServiceResultEnum.FAIL.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "生成业务规则", description = "根据规则生成提示词与标签-模板绑定调用 LLM 生成业务规则文本")
    @PostMapping("/generate-business-rule")
    public ApiResult<String> generateBusinessRule(@Valid @RequestBody RuleGenerateDTO generateDTO) {
        try {
            String rule = agentConfigService.generateBusinessRule(generateDTO);
            return ApiResult.success(rule, "操作成功");
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(ServiceResultEnum.FAIL.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "AI 打标", description = "对 bindings 中 tagName 为空的项调用 LLM 打标，结果仅写 llm_log，前端展示后随保存编排落库")
    @PostMapping("/ai-tag")
    public ApiResult<AiTagResultVO> aiTag(@Valid @RequestBody AiTagRequestDTO request) {
        try {
            AiTagResultVO result = agentConfigService.aiTag(request);
            return ApiResult.success(result);
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(ServiceResultEnum.FAIL.getCode(), e.getMessage());
        }
    }

    @Operation(
            summary = "调试沙箱",
            description = "使用前端传入的路由、模板、对话历史、业务规则进行单轮决策与变量替换，返回统一决策 VO（LlmDecisionResponse）："
                    + " selectedTemplateId、variables、thought、confidence；沙箱会填充 content（变量替换后的发送内容）。"
    )
    @PostMapping("/debug-sandbox")
    public ApiResult<LlmDecisionResponse> debugSandbox(@Valid @RequestBody SandboxTestDTO testDTO) {
        try {
            LlmDecisionResponse result = agentConfigService.debugSandbox(testDTO);
            return ApiResult.success(result);
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(ServiceResultEnum.FAIL.getCode(), e.getMessage());
        }
    }

    @Operation(summary = "版本历史列表", description = "按 agent_config_id 查询快照版本列表，版本号降序，供前端版本历史面板展示")
    @GetMapping("/snapshots")
    public ApiResult<List<AgentConfigSnapshotVO>> listSnapshots(@RequestParam Long agentConfigId) {
        List<AgentConfigSnapshotVO> list = agentConfigService.listSnapshots(agentConfigId);
        return ApiResult.success(list != null ? list : List.of());
    }

    @Operation(summary = "恢复快照", description = "按快照 id 返回与加载页一致的结构（编排+路由+全部模板与勾选合并），前端渲染后可编辑再保存")
    @GetMapping("/snapshots/{snapshotId}/restore")
    public ApiResult<AgentConfigLoadVO> restoreSnapshot(@PathVariable Long snapshotId) {
        AgentConfigLoadVO vo = agentConfigService.getSnapshotForRestore(snapshotId);
        if (vo == null) {
            return ApiResult.fail(ServiceResultEnum.FAIL.getCode(), "快照不存在或内容无效");
        }
        return ApiResult.success(vo);
    }
}

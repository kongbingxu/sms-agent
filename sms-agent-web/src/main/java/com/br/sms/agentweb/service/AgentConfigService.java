package com.br.sms.agentweb.service;

import com.br.sms.agentweb.dto.AgentConfigDTO;
import com.br.sms.agentweb.dto.AgentConfigLoadVO;
import com.br.sms.agentweb.dto.AgentConfigSnapshotVO;
import com.br.sms.agentweb.dto.AiTagRequestDTO;

import java.util.List;
import com.br.sms.agentweb.dto.AiTagResultVO;
import com.br.sms.agentweb.dto.RuleGenerateDTO;
import com.br.sms.agentcommon.llm.dto.LlmDecisionResponse;
import com.br.sms.agentweb.dto.SandboxTestDTO;

/**
 * Agent编排服务接口
 *
 * @author Generated
 */
public interface AgentConfigService {

    /**
     * 按策略ID加载（新建策略时返回默认编排数据，已保存编排时返回编排表数据）
     */
    AgentConfigLoadVO loadByStrategyId(Long strategyId);

    /**
     * 保存Agent编排配置（含 bindings 全量替换、回写策略表）
     */
    AgentConfigDTO save(AgentConfigDTO configDTO);

    /**
     * 生成业务规则
     */
    String generateBusinessRule(RuleGenerateDTO generateDTO);

    /**
     * 调试沙箱，返回统一决策 VO（含 content 为变量填充后的发送内容）
     */
    LlmDecisionResponse debugSandbox(SandboxTestDTO testDTO);

    /**
     * AI 打标：仅对 bindings 中 tagName 为空的项调 LLM，仅写 llm_log，不写业务表
     */
    AiTagResultVO aiTag(AiTagRequestDTO request);

    /**
     * 按 agent_config_id 查询版本历史快照列表（版本号降序，不含 snapshot 大字段）
     */
    List<AgentConfigSnapshotVO> listSnapshots(Long agentConfigId);

    /**
     * 按快照 id 恢复：返回与加载页一致的结构（编排+路由+全部模板与勾选合并），前端可渲染后编辑再保存
     */
    AgentConfigLoadVO getSnapshotForRestore(Long snapshotId);
}

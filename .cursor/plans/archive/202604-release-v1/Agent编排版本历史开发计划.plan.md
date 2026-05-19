---
name: Agent编排版本历史开发计划
overview: 在保存 Agent 编排时写入快照表 sms_agent_config_snapshot，实现版本历史记录；先更新 strategy/agent_config 与 bindings，再将更新后的内容写入快照表，新快照 is_effective=1，同 agent_config_id 下旧快照 is_effective=0。入口在 AgentConfigController，本期仅实现保存时落快照，不实现恢复与版本列表接口。
todos: []
isProject: false
---

# Agent 编排版本历史开发计划

## 一、背景与范围

- **前序**：Agent 编排已有保存接口（POST /api/v1/agent-config），写 sms_agent_config、sms_template_tag_binding，回写 sms_strategy.agent_config_id。
- **本期目标**：每次保存后，将「当前编排 + 候选回复池绑定」以 JSON 快照形式写入 `sms_agent_config_snapshot`，便于后续版本列表与恢复。
- **表结构**：见 [.cursor/docs/数据库设计.md](../../docs/数据库设计.md) 中 `sms_agent_config_snapshot`。字段：id, agent_config_id, version_no, snapshot, is_effective, extend, is_delete, create_en, create_cn, update_en, update_cn, create_time, update_time。

## 二、流程约定

1. **保存流程（现有 + 快照）**
   - 先执行现有逻辑：更新/插入 sms_agent_config，物理删除旧 bindings 后全量插入 sms_template_tag_binding，回写 sms_strategy.agent_config_id。
   - 再生成快照 JSON（见下），将该 agent_config_id 下所有快照的 is_effective 置为 0，插入新快照行（version_no = 该 agent_config_id 下 max(version_no)+1，无则 1），is_effective=1，create_en/update_en 等填 "system"。
2. **快照 JSON 结构**
   - 仅两个业务字段即可支持后续恢复：
     - **agentConfig**：编排主表快照（id, initialTemplateId, taggingPrompt, ruleGenPrompt, businessRulePrompt, summaryPrompt, modelRoute, mockVariable, extend）。
     - **templateTagBindings**：候选回复池勾选及标签，仅已选绑定，每项 { templateId, tagName, tagSource }。
3. **本期不实现**：版本历史列表接口、恢复版本接口（后续迭代）。

## 三、开发任务

| 步骤 | 内容 |
|------|------|
| 1 | common：新增实体 SmsAgentConfigSnapshot、Mapper SmsAgentConfigSnapshotMapper。 |
| 2 | web：新增快照 JSON 结构 DTO（或内部 POJO），实现「由当前 config + bindings 构建 snapshot 字符串」的工具方法。 |
| 3 | web：在 AgentConfigServiceImpl.save 中，在现有写库逻辑成功后，调用快照写入（置旧 is_effective=0，插入新快照，version_no 递增）。 |
| 4 | 入口：仍为现有 **POST /api/v1/agent-config**，保存时自动落快照，无需新增 Controller 接口；版本列表/恢复接口后续迭代。 |

## 四、涉及表与模块

- **表**：sms_agent_config_snapshot（新增写入）、sms_agent_config、sms_template_tag_binding（仅读当前用于拼快照）。
- **模块**：sms-agent-common（实体、Mapper）、sms-agent-web（Service 内快照逻辑、DTO/POJO）。

## 五、验收

- 保存编排后，sms_agent_config_snapshot 中新增一行，agent_config_id、version_no 正确，snapshot 为合法 JSON 且含 agentConfig 与 templateTagBindings；同 agent_config_id 下仅最新一条 is_effective=1，其余为 0；create_en/update_en 为 "system"。

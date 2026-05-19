# Agent 编排版本历史（快照） - 测试用例

> 依据：[.cursor/plans/archive/202604-release-v1/Agent编排版本历史开发计划.plan.md](../plans/archive/202604-release-v1/Agent编排版本历史开发计划.plan.md)
> 入口：POST {BASE}/api/v1/agent-config（保存时自动落快照，无新接口）
> 涉及表：sms_agent_config_snapshot（新增写入）、sms_agent_config、sms_template_tag_binding、sms_strategy

---

## 场景 1：首次保存编排后落快照

- 前置条件：
  - 存在有效策略（strategy）及可选模板（template），可新建编排或更新已有编排
- 操作：调用 POST /api/v1/agent-config 保存编排（strategyId、initialTemplateId、bindings 等合法入参）
- 预期：
  - 接口返回 code="1"
  - sms_agent_config_snapshot 中新增 1 条记录
  - 该记录 agent_config_id 与当前编排 id 一致
  - version_no = 1
  - is_effective = 1
  - snapshot 为合法 JSON，且包含根节点 agentConfig、**promptRoutes**、templateTagBindings
  - create_en、update_en 为 "system"

## 场景 2：同一编排再次保存后版本递增且仅最新生效

- 前置条件：
  - 已完成一次保存，得到 agent_config_id = C，且该 agent_config_id 下已有 1 条快照（version_no=1, is_effective=1）
- 操作：再次调用 POST /api/v1/agent-config，入参带 id=C、同一 strategyId，可修改 bindings 等
- 预期：
  - 接口返回 code="1"
  - sms_agent_config_snapshot 中该 agent_config_id 下共 2 条记录
  - 原快照 is_effective = 0，新快照 version_no = 2、is_effective = 1
  - 新快照 snapshot 为合法 JSON，含 agentConfig、**promptRoutes**、templateTagBindings
  - 新快照 create_en、update_en 为 "system"

## 场景 3：快照 JSON 结构校验

- 前置条件：任意一次保存成功后的快照记录
- 校验内容：
  - snapshot 可被解析为 JSON
  - 根节点含 agentConfig（对象）、**promptRoutes（数组）**、templateTagBindings（数组）
  - agentConfig 含字段：id, initialTemplateId, taggingPrompt, ruleGenPrompt, businessRulePrompt, summaryPrompt, mockVariable, extend（模型路由已迁至 promptRoutes）
  - promptRoutes 每项含：promptType, routeMode, modelRoute, cybotToken, cybotRobotId, cybotUserName
  - templateTagBindings 每项含：templateId, tagName, tagSource

# 策略与 Agent 编排闭环修复计划

> 依据「策略配置 & Agent 配置逻辑闭环检查报告」结论，对未闭环项进行修复。本文档记录修复项与完成状态。

---

## 一、修复项清单

### 1. bindings 传 null 时返回保存失败

- **问题**：文档约定「传 null 保持原样」，实现为传 null 时先清空再不插入，导致误清空。
- **修复**：
  - 保存编排时 **bindings 不能为 null**；若为 null，抛出 `IllegalArgumentException("bindings不能为null，传空数组[]表示清空绑定")`，Controller 捕获后返回 **code="0"**。
  - 传 **[]** 仍表示清空该编排下所有绑定。
- **涉及**：`AgentConfigServiceImpl.save()` 增加 null 校验；接口文档与功能描述更新为「bindings 不能为 null」。
- **状态**：Done

---

### 2. 统一改为 tagName，移除 tagId

- **问题**：文档与 DDL 约定存标签**名称**（tag_name），实体与部分 DTO 使用 tagId（Long），前后端不一致。
- **修复**：
  - **实体**：`SmsTemplateTagBinding` 字段由 `Long tagId` 改为 `String tagName`，映射表字段 `tag_name`。
  - **DTO**：`AgentConfigDTO.BindingItem`、`RuleGenerateDTO.TemplateTagItem`、`AgentConfigSnapshotContent.TemplateTagBindingItem` 仅保留 **tagName**，移除 tagId。
  - **Service**：保存/加载/快照/沙箱中所有 `getTagId()/setTagId()` 改为 `getTagName()/setTagName()`。
  - **Task**：`LlmDecisionRequest.Template`、`ReplyProcessServiceImpl` 中 tagId 改为 tagName。
  - **文档与规则**：`.cursor/docs/strategy/`、`.cursor/docs/agent/`、`.cursor/rules/agent/`、`.cursor/tests/agent/`、`.cursor/plans/` 中所有 tagId/tag_id 描述改为 tagName/tag_name。
- **状态**：Done

---

### 3. 策略复制业务异常返回 code=0

- **问题**：创建策略（复制）时，源策略不存在、商户不一致等抛 `IllegalArgumentException`，经 GlobalExceptionHandler 统一返回 **code="500"**，与接口文档「业务失败 code=0」不一致。
- **修复**：在 `StrategyController.create()` 中 try-catch `IllegalArgumentException`，返回 `ApiResult.fail(ServiceResultEnum.FAIL.getCode(), e.getMessage())`，即 **code="0"**。
- **状态**：Done

---

### 4. 保存编排回写 is_delete=0

- **问题**：文档约定保存编排后「将 is_delete 置为 0（策略激活）」，实现仅回写 agent_config_id、is_effective，未 set is_delete。
- **修复**：`AgentConfigServiceImpl.save()` 中回写策略的 `LambdaUpdateWrapper` 增加 `.set(SmsStrategy::getIsDelete, 0)`。
- **状态**：Done

---

### 5. AI 打标接口实现

- **问题**：接口文档与流程图存在 `POST /api/v1/agent-config/ai-tag`，Controller 未实现。
- **修复**：
  - 新增 `AiTagRequestDTO`（taggingPrompt 必填、bindings 必填、agentConfigId 可选）、`AiTagResultVO`（summary、model、parsed List<engineTemplateId, tagName>）。
  - `AgentConfigService` 新增 `aiTag(AiTagRequestDTO)`；`AgentConfigServiceImpl` 实现：过滤 bindings 中 tagName 为空的项，若无则抛「没有需要打标的模板」；组装 user 内容调 LLM（TAGGING 路由），解析响应为 parsed 列表并返回。
  - `AgentConfigController` 新增 `POST /ai-tag`，校验与异常返回 code=0。
- **状态**：Done

---

### 6. 策略规则引用修复

- **问题**：`.cursor/rules/strategy/策略配置功能.mdc` 引用不存在的 `策略配置功能规则.md`。
- **修复**：将「详见 策略配置功能规则.md」改为「详见 策略配置功能描述.md」，并保留流程图、接口文档引用。
- **状态**：Done

---

### 7. 生成业务规则 agentConfigId 文档统一

- **问题**：接口文档写 agentConfigId 必填，功能描述写「不再传 agentConfigId」，实现为可选（不传时返回默认文案）。
- **修复**：接口文档中「生成业务规则」入参 agentConfigId 改为 **可选**，说明不传时无法调 LLM 则返回默认文案。
- **状态**：Done

---

## 二、涉及文件一览

| 类型 | 路径 |
|------|------|
| 实体 | sms-agent-common/.../SmsTemplateTagBinding.java |
| DTO | AgentConfigDTO.java, RuleGenerateDTO.java, AgentConfigSnapshotContent.java, AiTagRequestDTO.java, AiTagResultVO.java |
| Service | AgentConfigServiceImpl.java, AgentConfigService.java |
| Controller | StrategyController.java, AgentConfigController.java |
| Task | LlmDecisionRequest.java, ReplyProcessServiceImpl.java |
| 测试 | AgentConfigControllerSmokeTest.java, AgentConfigVersionHistoryTest.java |
| 文档 | .cursor/docs/strategy/策略配置功能描述.md, .cursor/docs/agent/Agent编排接口文档.md, agent编排功能规则.md |
| 规则 | .cursor/rules/strategy/策略配置功能.mdc, .cursor/rules/agent/agent编排功能.mdc |
| 测试规格 | .cursor/tests/agent/*.md, .cursor/plans/archive/202604-release-v1/Agent编排版本历史开发计划.plan.md |

---

## 三、验收建议

1. **保存编排**：请求 body 中 bindings 为 null → 返回 code="0"，message 含「bindings不能为null」。
2. **保存编排**：请求 bindings=[] → 保存成功，该编排下绑定清空；回写策略后 is_delete=0、is_effective=1。
3. **策略创建**：复制时源策略不存在 / 商户不一致 / 未配置编排 → 返回 code="0"，非 500。
4. **加载/保存/沙箱**：前后端仅使用 tagName；绑定表存 tag_name（VARCHAR），无 tag_id 字段参与业务。
5. **AI 打标**：`POST /api/v1/agent-config/ai-tag` 入参 taggingPrompt、bindings 必填；无待打标项时返回 code="0"「没有需要打标的模板」。

---

## 四、变更记录

| 日期 | 说明 |
|------|------|
| 2026-03-02 | 初版：完成 bindings null 校验、tagName 统一、策略异常 code=0、回写 is_delete=0、ai-tag 接口、规则引用与文档统一，并编写本计划。 |

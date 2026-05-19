================================================================================
Agent 编排功能 - 前端联调接口文档（与 sms-agent-web 代码一致，BASE = http://localhost:19628）
================================================================================

【模板标识】前后端统一使用 **engineTemplateId**（`sms_template.engine_template_id`）。表主键 `id` 不向前端暴露。

【提示词路由字段】加载/保存接口中 `promptRoutes` 每条为 `AgentConfigDTO.PromptRouteItem`：**llmMerchantId**、**llmMerchantName**（routeMode=1 时 id 必填），**不是** `modelRoute` 字段名。

一、统一响应（ApiResult）
  - 成功：code="1", message="操作成功", data=业务数据
  - 失败：code="0"|"100003"|"500", message=错误信息, data=null

二、业务流程（加载编排**仅**使用策略 ID）
  流程A - 新建策略 → 配置编排：
    1. POST /api/v1/strategies → 得 strategyId
    2. GET /api/v1/agent-config/load?strategyId=X
    3. POST /api/v1/agent-config → 保存（回写 agent_config_id、激活策略）

  流程B - 复制策略：
    1. POST /api/v1/strategies（带 sourceStrategyId）→ 得 **strategyId**（及 data.agentConfigId 仅供展示）
    2. GET /api/v1/agent-config/load?strategyId=**新策略 id** → 与流程 A 相同入口（代码无 GET /agent-config/{agentConfigId}）

  流程C - 编辑已有策略：
    1. GET /api/v1/agent-config/load?strategyId=X
    2. POST /api/v1/agent-config

  流程D - 页内辅助：
    POST /api/v1/agent-config/ai-tag
    POST /api/v1/agent-config/generate-business-rule
    POST /api/v1/agent-config/debug-sandbox
    GET  /api/v1/agent-config/snapshots?agentConfigId=
    GET  /api/v1/agent-config/snapshots/{snapshotId}/restore

================================================================================
三、接口列表
================================================================================

--------------------------------------------------------------------------------
1. 按策略 ID 加载编排
--------------------------------------------------------------------------------
GET {BASE}/api/v1/agent-config/load?strategyId={Long}

- strategyId：策略主键，必填。
- 策略不存在：code="0", message="策略不存在"
- 策略无 agent_config_id：模板列表 + 默认 4 条 promptRoutes（routeMode=1）+ availableLlmModels + 默认配置填充的提示词。
- 有 agent_config_id：完整编排 + 模板勾选/标签 + availableLlmModels。

返回 data：`AgentConfigLoadVO`（id, initialEngineTemplateId, taggingPrompt, ruleGenPrompt, businessRulePrompt, summaryPrompt, mockVariable, **slientStartTime**, **slientEndTime**（短信静默区间，与 DB `slient_*` 对应）, promptRoutes, availableLlmModels, templates）。

promptRoutes 每条：promptType, routeMode, **llmMerchantId**, **llmMerchantName**, cybotToken, cybotRobotId, cybotUserName。

templates 每条：engineTemplateId, keyName, body, selected, tagName, tagSource。

--------------------------------------------------------------------------------
2. 保存编排
--------------------------------------------------------------------------------
POST {BASE}/api/v1/agent-config  
Content-Type: application/json  
Body：`AgentConfigDTO`

| 字段 | 必填 | 说明 |
|------|------|------|
| strategyId | 是 | 策略主键 |
| initialEngineTemplateId | 是 | 初始激活模板 engine_template_id |
| bindings | 是 | 不可为 null；**且不可为空列表**（代码 `CollectionUtils.isEmpty` 即拒绝，message「bindings不能为null」） |
| id | 否 | 有则更新该编排 |
| taggingPrompt / ruleGenPrompt / businessRulePrompt / summaryPrompt / mockVariable | 否 | |
| **slientStartTime** / **slientEndTime** | **是** | 短信静默起止（如 `HH:mm:ss`），**保存编排时必填**；与 [agent编排功能规则](agent编排功能规则.md) 第九节一致 |
| promptRoutes | 否 | 全量替换式写入；routeMode=1 时每条须含 llmMerchantId |
| snapshotRemark | 否 | 快照备注 |

错误示例：strategyId 空；bindings 空；初始模板空；route_mode=1 缺 llm_merchant_id；策略/编排不存在（文案以接口返回为准）。

--------------------------------------------------------------------------------
3. 生成业务规则
--------------------------------------------------------------------------------
POST {BASE}/api/v1/agent-config/generate-business-rule  
Body：`RuleGenerateDTO`

| 字段 | 必填 | 说明 |
|------|------|------|
| ruleGenPrompt | 是 | @NotBlank |
| bindings | 是 | @NotEmpty，元素为 TemplateTagItem（engineTemplateId、tagName、templateName、templateContent、tagSource 等） |
| route | 是（业务） | 须非 null；routeMode=1（AI 引擎）时 **llmMerchantId** 非空，否则 IllegalArgumentException |
| agentConfigId | 否 | 仅日志等辅助，非校验必填 |

成功 data：String（规则正文）。LLM 失败时可能返回固定提示文案（见实现）。

--------------------------------------------------------------------------------
4. AI 打标
--------------------------------------------------------------------------------
POST {BASE}/api/v1/agent-config/ai-tag  
Body：`AiTagRequestDTO`

| 字段 | 必填 | 说明 |
|------|------|------|
| taggingPrompt | 是 | @NotNull |
| bindings | 是 | @NotEmpty；仅对 tagName 为空的项调 LLM |
| route | 是（业务） | 同「生成业务规则」，须含合法 llmMerchantId（AI 引擎模式下） |
| agentConfigId | 否 | 可选 |

成功 data：`AiTagResultVO`（summary, model, parsed[]）。parsed 每项：engineTemplateId, tagName。  
无待打标项：code="0", message="没有需要打标的模板"。

--------------------------------------------------------------------------------
5. 调试沙箱
--------------------------------------------------------------------------------
POST {BASE}/api/v1/agent-config/debug-sandbox  
Body：`SandboxTestDTO`（与代码一致）

| 字段 | 必填 | 说明 |
|------|------|------|
| strategyId | 是 | @NotNull；用于解析策略/apiCode/agent_config_id 写日志 |
| businessRulePrompt | 是 | @NotBlank |
| templateList | 是（业务） | 至少一条 SandboxTemplateItem（engineTemplateId, keyName, body），否则拒绝 |
| routeMode / llmMerchantId | 条件 | routeMode=1（AI 引擎）时 llmMerchantId 必填 |
| chatHistory / userInput / mockVariable | 否 | |

成功 data：**LlmDecisionResponse**（common 模块）  
- selectedTemplateId：选中的 **engine_template_id**  
- selectedTagId：可能为 null  
- variables：Map  
- thought：String  
- confidence：Double  
- content：沙箱内为变量替换后的正文；校验失败时可能为**失败原因说明字符串**（非 null 发送内容）

--------------------------------------------------------------------------------
6. 版本历史列表
--------------------------------------------------------------------------------
GET {BASE}/api/v1/agent-config/snapshots?agentConfigId={Long}

- agentConfigId：必填 Query。
- 成功 data：`List<AgentConfigSnapshotVO>`（id, agentConfigId, versionNo, remark, isEffective, createTime, createEn）。agentConfigId 非法时可能返回空列表（见实现）。
- **快照内容**：`snapshot` JSON 内 **agentConfig** 须含 **静默起止字段**（与主表一致），恢复预览时一并带回加载 VO。

--------------------------------------------------------------------------------
7. 恢复快照（预览）
--------------------------------------------------------------------------------
GET {BASE}/api/v1/agent-config/snapshots/{snapshotId}/restore

- 成功 data：`AgentConfigLoadVO`（与加载页一致，可编辑后再走「保存编排」）。
- 快照无效：code="0", message="快照不存在或内容无效"

================================================================================
四、统一失败形态（节选）
================================================================================
参数校验失败：code="100003"。  
业务 IllegalArgumentException：多为 code="0"。  
系统异常：code="500"。

================================================================================
说明：{BASE} 替换为实际服务地址。
================================================================================

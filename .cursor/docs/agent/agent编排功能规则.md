# Agent 编排功能（Agent 编排业务唯一依据）

## 一、范围

- 仅后端实现（sms-agent-web 模块），前端由其他团队负责。
- 编排页只能从策略列表进入；入参至少包含 `strategyId` 及可选 `agentConfigId`。

## 二、数据来源

- 初始激活模板列表与候选回复池模板均来自 `sms_template`，按策略所属 **api_code** 查询（is_delete=0）。
- 已勾选状态通过关联 `sms_template_tag_binding`（by agent_config_id）确定；binding 中不存在的 template_id 视为未勾选。
- 按标签筛选模板由前端实现，后端不提供按标签筛选接口。

## 三、加载编排

- 有 agent_config_id：查 `sms_agent_config` + 按 api_code 查 `sms_template` + 按 agent_config_id 关联 `sms_template_tag_binding`，返回编排配置 + 全部模板及勾选/标签信息。
- 无 agent_config_id（新建策略）：仅按 api_code 查 `sms_template`，编排配置为空。

## 四、保存编排（唯一写入口）

- 不单独提供「绑定标签」或「AI 打标」接口；所有数据在右上角「保存配置」时统一提交。
- 入参包含：strategyId（必填）、initialEngineTemplateId（引擎模板 id）、bindings（含 **engineTemplateId**/tagName/tagSource）、business_rule_prompt、tagging_prompt、rule_gen_prompt、summary_prompt、promptRoutes（四类提示词路由）、mock_variable、**slient_start_time**、**slient_end_time**（短信静默起止，**保存时均必填**，格式与前端约定如 `HH:mm:ss`）。后端根据 api_code + engineTemplateId 解析出 template 主键再写 binding 表。
- 后端逻辑：
  1. 参数校验
  2. 写入/更新 `sms_agent_config`
  3. 按 agent_config_id 全量替换 `sms_agent_prompt_route`（以本次 promptRoutes 为准）
  4. 全量替换 `sms_template_tag_binding`（以本次 bindings 为准）
  5. 若有 strategyId：更新 `sms_strategy.agent_config_id` 并置 `is_delete=0`

## 五、可选接口

- **生成业务规则**（POST generate-rule）：Mock 或 LLM（prompt_type=RULE_GEN），返回 business_rule_prompt 建议值。
- **调试沙箱**（POST test）：Mock 或 LLM（prompt_type=DECISION），写 sms_llm_log，返回测试结果。
- 大模型接口未就绪时均用 Mock。

## 六、LLM 调用规范

### 6.1 AI 打标（prompt_type=TAGGING）

- **systemPrompt**：取 `sms_agent_config.tagging_prompt`（元提示词），内含打标规则、允许的标签列表、输出格式要求。
- **userPrompt**：未分类模板列表，格式 `[{"id": <engine_template_id>, "content": "模板内容..."}, ...]` 的 JSON 序列化。**id 使用 sms_template.engine_template_id**（即加载接口返回的 engineTemplateId），与下游发送一致。
- **模型/路由参数**：按 agent_config_id + prompt_type=TAGGING 查 `sms_agent_prompt_route`，取 route_mode、model_route（或百工三字段）；`temperature = 0.3`，`jsonMode = true`。
- **响应格式**：`Record<string, string>`，即 `{"<engine_template_id>": "标签名", ...}`（key 为 engine_template_id，value 为标签名称）。
- **模板标识**：前后端交互统一使用 **engineTemplateId**（sms_template.engine_template_id）；sms_template 表主键 id 仅后端存库与关联使用。加载接口 templates 仅返回 engineTemplateId；保存、打标、规则生成、沙箱入参/返参均使用 engineTemplateId。
- **Token 统计**：`prompt_tokens`、`completion_tokens`、`total_tokens` 记入 `sms_llm_log`。
- **日志写入**：写入 `sms_llm_log`，`prompt_type=TAGGING`，`route_mode`、`system_prompt`/`user_prompt`/`llm_response` 均记录完整内容。

### 6.2 生成业务规则（prompt_type=RULE_GEN）

- **systemPrompt**：取 `sms_agent_config.rule_gen_prompt`（元提示词）。
- **userPrompt**：已选模板及标签信息（从 `sms_template_tag_binding` + `sms_template` 组装）。
- **模型/路由参数**：按 agent_config_id + prompt_type=RULE_GEN 查 `sms_agent_prompt_route`。
- **响应格式**：纯文本，作为 `business_rule_prompt` 建议值返回给前端。
- **日志写入**：写入 `sms_llm_log`，`prompt_type=RULE_GEN`。

### 6.3 调试沙箱 / AI 决策（prompt_type=DECISION）

- **systemPrompt**：拼装 3 部分数据：
  1. 业务规则提示词（`sms_agent_config.business_rule_prompt`）
  2. 候选模板 Schema（从 `sms_template_tag_binding` + `sms_template` 组装）
  3. 模拟变量 / 用户画像（`mock_variable`，调试沙箱入参优先，否则取编排配置）
- **userPrompt**：用户输入内容（调试沙箱的 `userInput`；运行时为用户回复短信内容 + 对话历史）。
- **模型/路由参数**：按 agent_config_id + prompt_type=DECISION 查 `sms_agent_prompt_route`。
- **响应格式**（JSON）：
  ```json
  {
    "thought": "AI 决策思考过程",
    "selected_tag": "选择的标签ID",
    "selected_template": "选择的模板ID",
    "variables": {"product": "百度金融", "amount": "3000"},
    "confidence": 0.95,
    "summary": "对话摘要",
    "extract": {"customer_name": "张三", "amount": "3000"}
  }
  ```
- **数据落库**：
  - 客户回复流程**仅做 DECISION**，**不更新** `sms_session.summary`、`sms_session.extract`（由后续「对话总结」作业写入）；调试沙箱不更新 session。
  - `thought` 等 → 写入 `sms_message.llm_thought`（运行时场景；调试沙箱仅返回前端）
  - 完整请求/响应 → 写入 `sms_llm_log`，`prompt_type=DECISION`

## 七、标签枚举

标签由前端预设 8 种一级分类，前端传递对应的**标签名称**（tagName）给后端。后端 `sms_template_tag_binding.tag_name` 存储标签名称。

## 八、涉及表

`sms_strategy`、`sms_agent_config`、`sms_agent_prompt_route`、`sms_template_tag_binding`、`sms_template`；调试/规则生成涉及 `sms_llm_log`。

## 九、短信静默时间（工程参数）

- **维护方式**：仅通过现有 **加载编排 / 保存编排** 读写 `sms_agent_config.slient_start_time`、`slient_end_time`（对应前端「静默时间区间」），**不新增独立静默配置接口**。
- **保存校验**：保存编排时 **开始时间、结束时间均必填**；格式合法、成对校验不通过则 **拒绝保存**。
- **区间语义**：**跨日示例** `20:00:00`～`08:00:00` 表示 **当日 20:00** 起至 **次日 08:00** 止为静默窗口（结束时刻为次日，非当日早上）；开闭区间边界以实现与产品确认为准。
- **公共实现**：静默「当前是否在窗口内」与「MQ 延时到静默结束」统一由 **`sms-agent-common`** 的 **`com.br.sms.agentcommon.util.AgentSilentWindowHelper`** 计算（`isNowInSilentWindow` / `computeDelaySeconds`），避免 web/task 各写一套分支。
- **客户回复链路**：按 session→task→strategy→agent_config 读取两字段；**任一为 NULL 或空串**（含人为改库）→ **不应用静默**，MQ 延时 **仅按默认配置**，不延长到「静默结束」。
- **首次触达作业**（`sms-agent-task`，`FirstReachExecuteServiceImpl`）：已加载 `sms_agent_config` 且 **`AgentSilentWindowHelper.isNowInSilentWindow` 为 true** 时，**本调度跳过发送**（不将任务标为失败），下次调度在非静默时段可继续执行。
- **版本快照**：`sms_agent_config_snapshot.snapshot` 内 **agentConfig**（编排主表快照块）**须包含** `slient_start_time`、`slient_end_time`，恢复快照时静默一并还原。

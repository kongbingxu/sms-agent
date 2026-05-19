---
name: Agent编排功能开发计划
overview: Agent 编排页后端能力：仅做后端，编排页从策略列表进入；模板来自 sms_template（按 api_code），初始化通过关联 sms_template 与 sms_template_tag_binding 返回全部模板及已勾选状态（绑定表存 tag_name，保存时前端上送名称）；提供 AI 打标、生成业务规则辅助接口（仅写 sms_llm_log），业务数据唯一写入口为保存编排。参考 .cursor/docs/agent/Agent编排功能描述.md、.cursor/docs/agent/Agent编排接口文档.md、同批次 archive 下策略配置功能开发计划.plan.md。
todos: []
isProject: false
---

# Agent 编排功能开发计划

> **契约以代码与** [.cursor/docs/agent/Agent编排接口文档.md](../../docs/agent/Agent编排接口文档.md) **为准**；下文若出现已废弃路径（如按 agentConfigId 的 GET、modelRoute 字段名等），以当前文档与 Controller 实现为准。

## 一、范围与前提

- **范围**：仅后端实现；前端由其他团队负责。
- **入口**：编排页只能通过策略列表进入；入参至少包含当前策略的 `strategyId` 及可选的 `agentConfigId`（新建策略时为空）。
- **依据**：表结构以 [.cursor/rules/db-ddl.mdc](.cursor/rules/db-ddl.mdc) 为准；流程与策略侧约定以 [.cursor/plans/archive/202604-release-v1/策略配置功能开发计划.plan.md](.cursor/plans/archive/202604-release-v1/策略配置功能开发计划.plan.md) 及 [.cursor/rules/strategy/策略配置功能.mdc](.cursor/rules/strategy/策略配置功能.mdc) 为准。

## 二、编排页数据来源

- **初始激活模板列表**：与「候选回复池」共用同一套模板数据，均来自 `**sms_template`**。进入编排页时已具备 **api_code**（由策略所属商户决定），后端按 **api_code** 查询 `sms_template`（且 `is_delete=0`）得到模板列表。
- **候选回复池（已勾选/未勾选）**：同一套 `sms_template` 结果，与 `**sms_template_tag_binding`** 关联（关联键为当前编排的 `agent_config_id`）。
  - 若存在 `agent_config_id`：通过关联查询返回「全部模板 + 每条是否已勾选 + 已绑定标签及 tag_source」；**binding 中不存在的 template_id 视为未勾选**。
  - 若为新建策略、尚无 `agent_config_id`：仅返回按 api_code 查询到的全部模板，勾选与标签均为空。
- **按标签筛选**：由前端基于上述全量数据自行实现，后端不提供按标签筛选接口。

## 三、初始化接口（加载编排）

- **作用**：供前端渲染「初始激活模板选择」「候选回复池与勾选/标签」「业务规则」「元提示词」「模型路由」「沙箱模拟数据」等。
- **行为**：
  - 若有 `agent_config_id`：查询 `sms_agent_config` 得到编排配置；按 **api_code** 查 `sms_template`，再按 **agent_config_id** 关联 `sms_template_tag_binding`，返回全部模板及每条的是否勾选、标签、tag_source。
  - 若无 `agent_config_id`：仅按 **api_code** 查 `sms_template` 返回模板列表；编排配置可为空或默认值。
- **不提供**：按标签筛选模板的接口。

## 四、保存编排（唯一写编排数据的入口）

- **触发**：用户在编排页右上角点击「保存配置」。
- **入参**：需包含策略标识（如 `strategyId`），以及本次要持久化的全部内容：
  - 初始激活模板：`initial_template_id`
  - 标签与模板绑定关系：如 `bindings: [{ templateId, tagName, tagSource }]`（标签名由前端上送，含手动与 AI 打标结果，保存前整理好随 Body 提交）
  - 业务规则：`business_rule_prompt`
  - 三种元提示词：`tagging_prompt`、`rule_gen_prompt`、`summary_prompt`
  - 模型路由：`model_route`
  - 沙箱模拟数据：`mock_variable`（如 JSON 字符串）
  - 以及其它 `sms_agent_config` 需落库字段（若有）
- **后端逻辑**：
  1. 参数校验与配置完整性校验
  2. 写入或更新 `**sms_agent_config`**（含上述字段）
  3. 根据当前 `agent_config_id` **物理删除**旧的 `**sms_template_tag_binding`** 记录，再全量插入本次提交的 bindings（绕过 `@TableLogic` 逻辑删除）
  4. 若入参包含 `**strategyId`**：更新 `**sms_strategy`**，将 `agent_config_id` 置为当前编排配置 id（新建时取 insert 后得到的 id），并将 `**is_delete` 置为 0**
- **不提供**：单独的「绑定标签」接口；绑定关系与标签名称均在本次保存中统一提交并落库。**AI 打标**、**生成业务规则**为辅助接口：仅调 LLM 并写 `sms_llm_log`，不写业务表，结果由前端展示后随「保存编排」提交。

## 五、生成业务规则（可选接口）

- **用途**：根据当前已选模板及标签信息生成一段业务规则文案，供前端填入「业务规则」输入框，最终通过「保存编排」提交。
- **入参**：agentConfigId、ruleGenPrompt（前端必传）、bindings（前端必传）。后端将 ruleGenPrompt 与 bindings 组装 LLM 请求，仅写 `sms_llm_log`，返回生成的规则文本。
- **说明**：大模型接口未就绪时可用 Mock 返回固定或规则生成的文案。

## 五.1、AI 打标（可选接口）

- **用途**：对当前已勾选且未绑标签的模板调用 LLM 生成标签名称，结果供前端展示，用户确认后随「保存编排」提交。
- **入参**：agentConfigId、taggingPrompt（前端必传）、bindings（每条 templateId、templateName、templateContent 前端必传）。后端过滤出 tagName 为空的项，仅对这些项调 LLM，仅写 `sms_llm_log`，不写 `sms_template_tag_binding`。
- **说明**：大模型接口未就绪时可用 Mock 返回约定结构。

## 六、调试沙箱（可选接口）

- **用途**：用模拟用户输入与可选 `mock_variable` 做一次决策测试。
- **行为**：后端使用当前编排的 `business_rule_prompt`、模板 Schema、`mock_variable` 等拼装提示词，调用大模型（或 Mock，`llm_type=DECISION`），将请求/响应记入 `sms_llm_log`，并返回测试结果（如选中模板、llm_thought 等）。大模型未就绪时可用 Mock 返回约定结构。

## 七、核心数据流（后端视角）

```text
策略列表进入编排页（strategyId + 可选 agentConfigId）
  → 若有 agent_config_id：查 sms_agent_config + 按 api_code 查 sms_template + 按 agent_config_id 关联 sms_template_tag_binding
  → 若无 agent_config_id：仅按 api_code 查 sms_template
  → 返回：编排配置 + 全部模板及勾选/标签信息

用户编辑后点击「保存配置」
  → 校验 → 写入/更新 sms_agent_config → 批量更新 sms_template_tag_binding
  → 若带 strategyId：更新 sms_strategy.agent_config_id 与 is_delete=0
```

## 八、涉及表与模块

- **表**：`sms_strategy`、`sms_agent_config`、`sms_template_tag_binding`、`sms_template`；调试/规则生成若落库则涉及 `sms_llm_log`。
- **模块**：Agent 编排相关接口与逻辑均在 **sms-agent-web**。

---

## 九、后端接口清单与实现要点


| 序号  | 接口名称          | 方法   | URL                                                                   | 说明                                                                                                                                                                                                                                                                 |
| --- | ------------- | ---- | --------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| 1   | 加载 Agent 编排配置 | GET  | `{BASE}/api/v1/agent-config/{agentConfigId}` 或按 strategyId+apiCode 约定 | 若有 agentConfigId：查 sms_agent_config；按 api_code 查 sms_template；按 agent_config_id 关联 sms_template_tag_binding，返回全部模板及勾选/标签。若无 agentConfigId：仅按 api_code 查 sms_template。需支持「通过 strategyId 解析 api_code」或入参带 apiCode。                                                   |
| 2   | 保存 Agent 编排配置 | POST | `{BASE}/api/v1/agent-config`                                          | Body 含 strategyId（必填）、id（有则更新）、initial_template_id、bindings（**tagName** 前端上送）、各 prompt、model_route、mock_variable。写入/更新 sms_agent_config；物理删除旧 binding 后全量插入 sms_template_tag_binding（存 **tag_name**）；若有 strategyId 则更新 sms_strategy.agent_config_id 与 is_delete=0。 |
| 3   | 生成业务规则（可选）    | POST | `{BASE}/api/v1/agent-config/generate-business-rule`                   | Body 含 **agentConfigId、ruleGenPrompt、bindings**（均前端必传）。Mock 或调用 LLM（llm_type=RULE_GEN），仅写 sms_llm_log，返回 business_rule_prompt 建议值。                                                                                                                                 |
| 4   | AI 打标（可选）     | POST | `{BASE}/api/v1/agent-config/ai-tag`                                   | Body 含 **agentConfigId、taggingPrompt、bindings**（bindings 每条 templateId/templateName/templateContent 必传）。后端过滤 tagName 为空的项，Mock 或调用 LLM（llm_type=TAGGING），仅写 sms_llm_log，返回打标结果。                                                                                    |
| 5   | 调试沙箱（可选）      | POST | `{BASE}/api/v1/agent-config/debug-sandbox`                            | Body：agentConfigId、userInput、mockVariable。拼装提示词后 Mock 或调用 LLM（llm_type=DECISION），写 sms_llm_log，返回测试结果。                                                                                                                                                             |


- 统一响应格式与 BASE 与 [.cursor/rules/strategy/策略配置接口文档](.cursor/rules/strategy/策略配置接口文档) 保持一致；若项目有 [.cursor/rules/api-response-format.mdc](.cursor/rules/api-response-format.mdc)，以之为准。

## 十、实现要点（与现有代码对照）


| 规则要求                                         | 动作                                                                                                         |
| -------------------------------------------- | ---------------------------------------------------------------------------------------------------------- |
| 模板数据来自 sms_template，按 api_code 查询            | 编排加载/模板列表不再依赖下游或 Redis，改为查 sms_template（api_code + is_delete=0）。                                           |
| 初始化返回全部模板 + 已勾选（关联 sms_template_tag_binding） | 一次接口内：查 sms_template 左联或子查询 sms_template_tag_binding（by agent_config_id），返回每条模板的 selected、tags、tag_source。 |
| 不单独提供绑定标签接口；提供 AI 打标、生成业务规则辅助接口（仅写 llm_log）  | 保存接口 Body 接收完整 bindings（**tagName**）；AI 打标 / 生成业务规则入参见接口文档，仅写 sms_llm_log，不写 sms_template_tag_binding。     |
| 保存时回写策略表                                     | AgentConfigDTO 含 strategyId；保存后 update sms_strategy.agent_config_id 与 is_delete=0（与策略配置功能开发计划一致）。          |


## 十一、建议实现顺序（Todo）

1. **加载编排**：GET 编排配置接口，支持有/无 agent_config_id；按 api_code 查 sms_template；按 agent_config_id 关联 sms_template_tag_binding，组装 VO（全部模板 + 勾选 + 标签）。
2. **保存编排**：POST 保存接口，接收 strategyId、initial_template_id、bindings、各 prompt、model_route、mock_variable；写/更新 sms_agent_config；全量更新该 agent_config_id 下的 sms_template_tag_binding；若有 strategyId 则回写 sms_strategy。
3. **生成业务规则（可选）**：POST generate-business-rule，入参 agentConfigId、ruleGenPrompt、bindings（前端必传），Mock 或 LLM 生成 business_rule_prompt 并返回，仅写 sms_llm_log。
4. **AI 打标（可选）**：POST ai-tag，入参 agentConfigId、taggingPrompt、bindings（每条 templateId/templateName/templateContent 必传），后端过滤未打标项后 Mock 或 LLM 打标，仅写 sms_llm_log，返回打标结果。
5. **调试沙箱（可选）**：POST debug-sandbox，Mock 或 LLM 决策，写 sms_llm_log，返回结果。

## 十二、注意事项

- 项目约定使用 `log.warn()`，勿用 `log.info`。
- 大模型相关调用（TAGGING、RULE_GEN、DECISION）在接口文档未就绪前均用 Mock，保持接口契约不变。
- 编排页仅从策略列表进入，保存时 strategyId 必传，以便回写策略表。


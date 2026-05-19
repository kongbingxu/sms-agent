# Agent 编排功能 — 功能描述

> 本文档为 Agent 编排功能的业务与流程描述，不做接口级细节罗列。接口约定见 [Agent编排接口文档](Agent编排接口文档.md)，表结构见 [数据库设计](../数据库设计.md)。

---

## 一、功能概述

Agent 编排是「交互短信策略」下的配置页：为某一策略配置「初始激活模板」「候选回复池与标签」「业务规则」「元提示词」「模型路由」以及「调试沙箱」等，使任务执行时能按规则与 AI 决策选择合适的短信模板回复用户。

- **入口**：仅能从策略列表进入（新建策略或编辑已有策略）。
- **数据归属**：编排配置落在 `sms_agent_config`，模板与标签绑定落在 `sms_template_tag_binding`；绑定关系使用**标签名称**（tag_name），保存时前端上送名称。
- **写入口**：业务数据的唯一写入口是「保存编排」；AI 打标、生成业务规则仅调 LLM 并写 `sms_llm_log`，不写业务表，结果由前端展示后随「保存编排」一并提交。

---

## 二、入口与前置

- 从策略列表进入编排页时，前端已知 **strategyId**；列表项可能同时展示 **agentConfigId**（新建策略时为空，仅展示用）。
- 加载编排**统一**调用 `GET /api/v1/agent-config/load?strategyId=`；无独立「按 agentConfigId 加载」接口（复制策略后仍用新策略的 strategyId）。
- 模板列表与「初始激活模板」「候选回复池」共用同一数据源：按策略所属商户（api_code）从 `sms_template` 查询，并与 `sms_template_tag_binding` 关联得到勾选状态与标签名称（tag_name）、标签来源（tag_source）。

---

## 三、编排页能力概览

| 能力 | 说明 |
|------|------|
| 初始激活模板 | 选择一条模板作为会话首次触达时发送的内容。 |
| 候选回复池与勾选/标签 | 展示该商户下全部模板；用户勾选进入候选池，并为每条绑定标签（手动添加或 AI 打标）。绑定存 **标签名称**（tag_name），保存编排时前端上送名称。 |
| 业务规则 | 供 AI 决策使用的规则文案（可由「生成业务规则」辅助生成），保存时写入 business_rule_prompt。 |
| 元提示词 | 含智能打标提示词（tagging_prompt）、规则生成提示词（rule_gen_prompt）、对话总结提示词（summary_prompt），保存时一并写入编排配置。 |
| 模型路由 | 四类提示词路由（DECISION/TAGGING/RULE_GEN/SUMMARY），保存时写入 `sms_agent_prompt_route`（含 llm_merchant_id 等）。 |
| 沙箱模拟数据 | 调试沙箱使用的模拟变量（mock_variable），保存时写入编排配置。 |
| 短信静默时间 | 工程参数「静默时间区间」，对应 `slient_start_time` / `slient_end_time`（`HH:mm:ss`）；**保存编排时必填**；跨日如当日 20:00～次日 08:00 见 [agent编排功能规则](agent编排功能规则.md) 第九节。客户回复链路若库内两字段任一空则不应用静默。 |

按标签筛选、搜索等均在前端基于加载到的全量模板数据完成，后端不提供按标签筛选接口。

---

## 四、保存与回写

- 用户在编排页点击「保存配置」时，前端将当前配置整体提交（含 strategyId、initial_template_id、各 prompt、model_route、mock_variable、**静默起止时间（必填）**、**bindings**）。
- **bindings** 为「模板–标签名称–来源」的全量列表；后端对该编排下旧绑定做**物理删除**后，再按本次 bindings 全量插入。绑定表存 **tag_name**（标签名称），不存 tag_id。
- 若请求带 strategyId，保存后回写 `sms_strategy.agent_config_id` 并将策略的 `is_delete` 置为 0（策略激活）。

---

## 五、辅助能力（仅调 LLM + 写 llm_log）

以下能力均**不写业务表**，只调用 LLM 并写 `sms_llm_log`，结果供前端展示或填入输入框，最终通过「保存编排」落库。

| 能力 | 说明 |
|------|------|
| **AI 打标** | 前端传编排配置 ID、打标提示词（tagging_prompt，必传）、当前已勾选模板列表（每条 templateId、templateName、templateContent 必传）。后端仅对 **未绑定标签**（tagName 为空）的项调 LLM 打标，返回打标结果供前端刷新展示；用户确认后随「保存编排」提交。 |
| **生成业务规则** | 前端传编排配置 ID、规则生成提示词（rule_gen_prompt，必传）、已勾选模板及标签的绑定列表（bindings，必传）。后端组装 LLM 请求，返回生成的规则文案，前端填入「业务规则」输入框，再通过「保存编排」提交。 |
| **调试沙箱** | 前端传编排配置 ID、可选 userInput、mockVariable。后端用当前编排的业务规则与模板信息拼装提示词，调 LLM 做一次决策测试，写 sms_llm_log，返回选中模板与思考过程，供调试用。 |

---

## 六、数据来源与涉及表

- **模板**：`sms_template`（按 api_code，is_delete=0）。加载接口向前端仅返回 **engineTemplateId**、keyName、body、selected、tagName、tagSource；主键 id 仅后端使用。
- **编排配置**：`sms_agent_config`（initial_template_id 存模板主键，由后端根据 initialEngineTemplateId 转换写入）。
- **模板–标签绑定**：`sms_template_tag_binding`（agent_config_id、template_id（主键）、**tag_name**、tag_source）；保存编排时前端上送 **engineTemplateId** + tagName，后端按 api_code + engineTemplateId 解析 template_id 再写入。
- **策略回写**：`sms_strategy`（agent_config_id、is_delete）。
- **LLM 调用记录**：`sms_llm_log`（TAGGING、RULE_GEN、DECISION 等类型）。

---

## 七、注意事项

1. **标签名称**：绑定表存 tag_name（VARCHAR），保存编排时前端上送 tagName，不送 tagId。
2. **唯一写入口**：业务表（含 bindings）仅通过「保存编排」写入；AI 打标、生成业务规则不写 sms_template_tag_binding 等业务表。
3. **模板标识**：前后端交互统一使用 **engineTemplateId**（`sms_template.engine_template_id`）；模板表主键 id 仅后端存库与关联使用。加载接口 templates 仅返回 engineTemplateId；保存编排、AI 打标、生成业务规则、调试沙箱的入参/返参均使用 engineTemplateId。
4. **版本快照**：保存生成快照时，**agentConfig 块须包含静默起止字段**，与主表一致，便于恢复历史版本时带回静默配置。

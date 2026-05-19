---
name: 客户回复-LLM对接与三重校验
overview: 客户回复阶段二：模板 id 统一为 engine_template_id；LLM 返参解析与回写（sms_llm_log、sms_message.llm_thought、sms_message.template_id）；三重合法性校验（模板/变量/模板内变量非空）；extract 按 key 合并保留最新。依据 .cursor/docs/reply/客户回复功能描述.md。
todos: []
isProject: false
---

# 客户回复 — LLM 对接与三重校验 开发计划

## 一、范围与前提

- **范围**：阶段二（UserReplyMQConsumer → ReplyProcessService）中与 LLM 对接、合法性校验、extract 写入相关的实现。
- **依据**：[.cursor/docs/reply/客户回复功能描述.md](.cursor/docs/reply/客户回复功能描述.md)（3.4 模板与落库约定、3.5 三重合法性校验、3.6 extract 写入规则）。
- **不包含**：阶段一接收回调、手机号解密、RocketMQ 规范适配、对话总结作业。

## 二、模板 id 与落库约定

- **sms_message.template_id**：一律存 **engine_template_id**（Long）。
- **LLM 返参**：`selected_template` 对应 **sms_template.engine_template_id**；解析得到 **engine_template_id（Long）** 后统一用于：
  - 调用短信引擎的 templateId
  - `sms_llm_log.selected_template_id`
  - `sms_message.llm_thought.selected_template`
  - `sms_message.template_id`
- **TODO：字段名统一**：若后续接口字段名与 engine_template_id 统一，需同步文档与代码。

## 三、LLM 返参解析与回写

1. 解析 LLM 返回的 `finalContent`（或约定字段）得到：`selected_template`（→ engine_template_id）、`variables`、`thought`、`content` 等。
2. 将 **engine_template_id（Long）** 写入：`sms_llm_log.selected_template_id`、`sms_message.llm_thought.selected_template`、`sms_message.template_id`。
3. 本期 Mock 可继续返回固定 engine_template_id，保持与真实对接同一套落库逻辑。

## 四、三重合法性校验

在调用短信引擎发送前执行，**任一不通过则不发短信**，仅记日志：

| 序号 | 校验项 | 规则 |
|------|--------|------|
| ① | 模板合法性 | 返回的 engine_template_id 必须在当前**候选模板集合**内（agent_config_id → sms_template_tag_binding → engine_template_id 集合） |
| ② | 变量合法性 | LLM 返回的 variables 的 **key 集合** = 当前选中模板所需变量集合（不多不少），且每个 **value 非空** |
| ③ | 模板内变量非空 | 用 variables 填充模板内容后，不允许仍有未替换占位符或空值 |

实现顺序建议：先①再②再③；校验通过后才执行写入 sms_message、更新 sms_session（含 extract）、调用引擎。

## 五、extract 写入规则

- **时机**：三重合法性校验通过后。
- **规则**：用当次 LLM 返回的 **variables** 更新 **session.extract**：**按 key 合并、保留最新**。
  - 已有 key：当次 value 覆盖；
  - 新增 key：写入；
  - 当次未出现的 key：保留 session 原值，不删除。
- **summary**：不在本流程写入，由后续「对话总结」作业写入。

## 六、实现顺序（Todo）

1. **模板 id 统一**：sms_message.template_id、sms_llm_log.selected_template_id、llm_thought.selected_template 均使用 engine_template_id（Long）；Mock 与真实 LLM 统一此逻辑。
2. **LLM 返参解析与回写**：解析 selected_template → engine_template_id，回写上述四处；写入 sms_llm_log 时带上 selected_template_id。
3. **三重合法性校验**：实现 ① 模板合法性 → ② 变量合法性 → ③ 模板内变量非空；不通过时仅打日志、不发送短信。
4. **extract 按 key 合并**：校验通过后，将当次 variables 与 session.extract 按 key 合并（保留最新），写回 sms_session.extract。
5. **（可选）字段名统一 TODO**：在代码或文档中标注若接口字段名统一为 engine_template_id 时的同步点。

## 七、涉及模块与表

- **模块**：sms-agent-task（ReplyProcessServiceImpl 等）。
- **表**：sms_llm_log（selected_template_id）、sms_message（template_id、llm_thought）、sms_session（extract）、sms_template_tag_binding / sms_template（候选集与变量定义）。

## 八、注意事项

- 项目约定使用 `log.warn()`，勿用 `log.info()`。
- 三重校验失败时使用 `log.error()` 或 `log.warn()` 记录原因，便于排查。

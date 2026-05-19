# LLM 对接说明

本文档描述本系统与 LLM 服务的对接约定、统一入口、各场景入返参及落库规则。表结构以 [数据库设计](../数据库设计.md) 为准。

---

## 一、统一入口与配置表

### 1.1 两个 HTTP 接口

| 用途 | 方法 | 路径（相对 base-url） | 说明 |
|------|------|----------------------|------|
| 内容生成 | POST | `/voice/llmApp/generate` | 四个场景（打标、生成规则、决策、对话总结）统一调用；入参 llmMerchantId + messages（JSON 字符串）；不传 apiCode；成功 code 为 "000000" |
| 获取商户可用模型 | POST | `/voice/llmApp/llmMerchants` | 不传 apiCode，拉取一次可用模型列表；成功 code 为 "000000"；data 可能为 JSON 数组字符串，需解析后落库 sms_llm_model |

### 1.2 配置表与路由

- **sms_llm_model**：存商户可用模型。字段含 id、api_code、llm_merchant_id、llm_merchant_name 等；数据可通过调用 llmMerchants 同步或后台维护。
- 表名以实际库表为准；若库表为 `sms_llm_model`（无空格），则实体 @TableName 为 `"sms_llm_model"`。
- **sms_agent_prompt_route**：编排提示词路由。存 **llm_merchant_id**、**llm_merchant_name**；调用 generate 时直接使用 route 上的 llm_merchant_id 作为请求体 llmMerchantId。
- **sms_llm_log**：保留 **model_route** 字段（可存模型名称或来源描述，便于日志可读）。

### 1.3 通用约定

- **variableMap**：调用 generate 时**完全不传**该参数（非必填，请求体不包含此字段）。
- **model、response_format** 等：以实际接口文档为准；若文档未要求则不再传。
- **系统提示词**：传入 generate 的 system.content 中若有变量，须在调用前**全部替换**后再发送。

---

## 二、内容生成接口（generate）入返参

### 2.1 入参结构（各场景通用）

- **llmMerchantId**：字符串；取值自 sms_agent_prompt_route.llm_merchant_id。
- **messages**：**JSON 字符串**（数组的序列化结果），如 `"[{\"role\":\"system\",\"content\":\"...\"},{\"role\":\"user\",\"content\":\"...\"}]"`。本系统使用 **JSON.toJSONString(messages)** 序列化后传入。
- **不传 apiCode**。

### 2.2 返参结构（成功 code 为 "000000"）

```json
{
  "code": "000000",
  "message": "成功",
  "data": {
    "llmMerchantId": 2024082223,
    "llmMerchantName": "呼入电网客服",
    "finalContent": "场景相关：打标为 JSON 字符串，规则生成为 Markdown，决策为 JSON 等",
    "timestamp": "1773283486002"
  }
}
```

- **code**：成功为字符串 **"000000"**。
- **data.timestamp**：时间戳字符串（毫秒），如 `"1773283486002"`。
- 决策类返参中，data 可能还包含 **selectedTemplate**（selectedTemplateId、variables）、**llmThought**、**confidence** 等；**finalContent** 解析逻辑保持不变（含 thought、selected_strategy、variables、confidence）。

---

## 三、场景一：AI 打标（TAGGING）

### 3.1 入参

- **llmMerchantId**：同上。
- **messages[0].role** = system，**content** = sms_agent_config.tagging_prompt（元提示词，变量已替换）；格式见下文「system prompt 要点」。
- **messages[1].role** = user，**content** = **JSON 数组字符串**，每项为 `{"id": <Long>, "content": "模板内容"}`。**id 为 Long 类型**，即 **engine_template_id**。

示例（user.content）：

```json
[
  {"id": 1735161048474249216, "content": "【大诚金融】您好，请问是{customer_name}先生/女士本人吗？我是贷后专员{agent_name}。"},
  {"id": 1735161048474249217, "content": "好的，已确认身份。您在{product}有一笔{amount}元账单待处理，逾期{overdue_days}天。"}
]
```

### 3.2 返参

- **data.finalContent**：字符串，内容为 **JSON 字符串**，如 `"{\"1735161048474249216\": \"身份核验-首问\", \"1735161048474249217\": \"身份确认-进入\"}"`。
- 解析后得到 Map<模板 id（Long 或字符串）, 标签名字符串>。本系统用 **Long 类型 engine_template_id** 与 sms_template_tag_binding、落库对齐。

### 3.3 落库

- 仅写 **sms_llm_log**（prompt_type=TAGGING，请求/响应完整内容）。
- 不打标结果不直接写 sms_template_tag_binding；由用户在编排页确认后随「保存编排」写入（tag_name 为 VARCHAR）。

### 3.4 system prompt 要点（参考）

- Role：金融催收业务专家，为短信模版打业务意图标签。
- Output：仅输出一个 JSON 对象，键为模版 id（Long 或字符串形式），值为「允许的标签列表」中的完整字符串（一级-二级，如「身份核验-首问」）。
- Input：JSON 数组 `[{ "id": <Long>, "content": "..." }, ...]`。
- Rules：value 必须与允许列表完全一致；语义含糊时用「其他通知-通用」。

---

## 四、场景二：根据选项生成规则（RULE_GEN）

### 4.1 入参

- **llmMerchantId**：同上。
- **messages[0].role** = system，**content** = sms_agent_config.rule_gen_prompt（变量已替换）；结构含 Role、Input Data、Output Goal（Part 1～4）、Tone。
- **messages[1].role** = user，**content** = 已选模版及标签的 JSON 数组字符串，如 `[{ "tag": "身份核验-首问", "content": "【大诚金融】您好，请问是{customer_name}..." }, ...]`。

### 4.2 返参

- **data.finalContent**：**纯文本 / Markdown**，即生成的业务规则系统提示词全文。
- 本系统将其作为 **business_rule_prompt** 建议值返回前端，不直接写 sms_agent_config；用户点击「保存配置」时再写入。

### 4.3 落库

- 仅写 **sms_llm_log**（prompt_type=RULE_GEN）。

---

## 五、场景三：决策（DECISION）— 客户回复 / 调试沙箱

### 5.1 入参

- **llmMerchantId**：同上。
- **messages[0].role** = system：业务规则中可含占位符 **{user_profile}**、**{chat_history}**、**{available_templates}**，调用前须替换为实际内容。  
  - **user_profile**：用户画像（如 session.extract 或案件变量 JSON）。  
  - **chat_history**：当前会话完整对话历史，JSON 数组，每项含 **role**（r=我方/机器人发送，c=客户回复）与 **content**。  
  - **available_templates**：**当前编排下已勾选的短信模板列表**（非策略列表），每项含 id、content、variables；大模型仅从该列表中**选择一条模板**，变量填槽由**本系统**用返回的 variables 填充模板 body 完成。
- **messages[1].role** = user：客户回复场景 = 当前用户回复（及可选历史）；沙箱 = userInput。

### 5.2 返参（以实际接口文档为准）

- **data.selectedTemplate**：selectedTemplateId（**Long**，即 engine_template_id）、variables（Map）。
- **data.llmThought**、**data.confidence**。
- **data.finalContent**（若返回）：**仅记录**（如写入 sms_llm_log）；**回复用户的内容只能是本系统用 variables 填充当前选中模板 body 后的 content**，并以此作为调用短信引擎的内容与 sms_message.content。

### 5.3 取值与落库

| 用途 | 取值来源 | 写入/使用位置 |
|------|----------|----------------|
| 调用短信引擎 templateId | selectedTemplate.selectedTemplateId（Long） | 发送接口 templateId |
| sms_message.template_id | 同上，engine_template_id | sms_message.template_id |
| sms_llm_log.selected_template_id | 同上 | sms_llm_log.selected_template_id |
| sms_message.llm_thought | thought、selected_template、variables、confidence 序列化为 JSON | sms_message.llm_thought |
| 发送内容 / sms_message.content | 本系统用 variables 填充模板 body 的结果 | 调用引擎、sms_message.content |
| session.extract | 当次 variables 与现有 extract 按 key 合并、保留最新 | sms_session.extract |

---

## 六、场景四：对话总结（SUMMARY）

- **触发**：后续「对话总结」作业，不在客户回复流程内。
- **入参**：llmMerchantId + messages（system = summary_prompt，user = 会话历史等，变量已替换）。
- **返参**：以实际接口文档为准（摘要文本、可选 extract）。
- **落库**：**sms_session.summary**（及可选 extract 合并）；**sms_llm_log**（prompt_type=SUMMARY）。

---

## 七、获取商户可用模型（llmMerchants）

### 7.1 入参

- 接口**不传 apiCode**（入参无 apiCode）。

### 7.2 返参（成功示例）

- **成功判断**：**code == "000000"**（字符串）。
- **data**：可能为 **JSON 数组的字符串**，需解析后得到模型列表；每项含 llmMerchantId、llmMerchantName 等。

```json
{
  "code": "000000",
  "message": "成功",
  "data": "[{\"llmMerchantId\":20240788,\"llmMerchantName\":\"GPT-4\"},...]"
}
```

### 7.3 与 sms_llm_model 的对应

- 本系统在**获取模板作业**中调用此接口：**全作业只调用一次**（不传 apiCode），将返回的模型列表按各有效商户（apicode）维度，先物理删除该商户在 sms_llm_model 的旧数据，再批量插入同一份列表（每条记录带当前 apicode），用于维护 **sms_llm_model**。
- **sms_agent_prompt_route** 存 llm_merchant_id、llm_merchant_name；调用 generate 时直接使用 route 上的 llm_merchant_id 作为请求体 llmMerchantId。

---

## 八、小结

- 四个与大模型交互的场景均调用 **POST /voice/llmApp/generate**；入参 **llmMerchantId + messages（JSON 字符串）**，**不传 apiCode、variableMap**；成功 **code 为 "000000"**；系统提示词变量先替换再传入。
- **打标**：user.content 中模板 **id 为 Long**（engine_template_id）；返参 finalContent 解析为 模板 id → 标签名。
- **决策**：finalContent 解析逻辑保持不变（含 thought、selected_strategy、variables、confidence）；给大模型的是**当前编排下已勾选的模板列表**，大模型从中择一；**回复用户的内容 = 本系统用 variables 填充模板 body 后的 content**。
- **sms_llm_model** 与 **sms_agent_prompt_route** 存 llm_merchant_id/llm_merchant_name；**sms_llm_log** 保留 model_route 字段。

---

## 九、配置项

- **llm.app.base-url**：LLM 服务根地址，如 `https://antaios-process-prec.100credit.cn/api/antaios-app-voice-prec`。未配置时 LlmAppGenerateClient 不发起请求并返回 null，业务可走 Mock 或跳过。

**客户端位置**：`LlmAppGenerateClient` 接口及 DTO（LlmGenerateRequest/Response、LlmMerchantsRequest/Response）位于 **sms-agent-common** 的 `com.br.sms.agentcommon.llm` 包；web 与 task 通过依赖 common 并扫描该包注入同一实现（LlmAppGenerateClientImpl），需引入 spring-boot-starter-webflux 以提供 WebClient.Builder。

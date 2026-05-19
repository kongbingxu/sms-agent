# 策略与 Agent 编排 — 全流程测试用例

> 用途：为前端联调与测试提供按业务顺序的调用场景，保证所有主流程可验证。  
> BASE：`http://localhost:19628`（可替换为实际环境）  
> 预期中均包含 **接口返回** 与 **DB 修改说明**。

---

## 一、流程概览

| 流程 | 说明 | 主要接口顺序 |
|------|------|----------------|
| A | 创建空白策略 → 首次配置编排 | 商户 → 策略编号 → 创建策略 → 加载编排 → 保存编排 |
| B | 复制已有策略 → 编辑编排 | 商户 → 源策略选项 → 策略编号 → 复制策略 → 按 agentConfigId 加载 → 保存编排 |
| C | 查看/编辑已有策略的编排 | 策略列表 → 加载编排 → 保存编排 |
| D | 编排页内辅助（可选） | 生成业务规则 / AI 打标 / 调试沙箱 |
| E | 默认配置（AI 默认提示词等） | 查询默认配置 → 修改默认配置 |

---

## 二、流程 A：创建空白策略并配置 Agent 编排

### 场景 A1：获取商户下拉

| 项目 | 内容 |
|------|------|
| 接口 | `GET /api/v1/strategies/merchants` |
| 入参 | 无 |
| 预期 | **返回**：code="1"，data 为数组，每项含 id、apiCode、merchantName。**DB**：无写操作；仅查询 `sms_api_code_config` WHERE is_delete=0。 |

---

### 场景 A2：生成策略编号

| 项目 | 内容 |
|------|------|
| 接口 | `GET /api/v1/strategies/strategy-code` |
| 入参 | 无 |
| 预期 | **返回**：code="1"，data 为字符串，格式 `SmsStrategy`+yyyyMMdd+4 位数字。**DB**：无写操作。 |

---

### 场景 A3：创建空白策略

| 项目 | 内容 |
|------|------|
| 接口 | `POST /api/v1/strategies` |
| 入参 | Body：`{"strategyCode":"<A2 返回>","apiCode":"3700001","strategyName":"M1-测试策略","userType":"M1 逾期"}` |
| 预期 | **返回**：code="1"，data 含 id、strategyCode、apiCode、strategyName、userType，agentConfigId 为空。**DB**：`sms_strategy` 新增 1 条：agent_config_id=NULL，is_effective=0，is_delete=0，strategy_code/api_code/strategy_name/user_type 为入参值。 |

---

### 场景 A4：按策略ID加载编排（无编排）

| 项目 | 内容 |
|------|------|
| 接口 | `GET /api/v1/agent-config/load?strategyId=<A3 的 data.id>` |
| 入参 | Query：strategyId |
| 预期 | **返回**：code="1"，data.id=null，data.templates 为该商户模板列表（来自 sms_template），各模板 selected=false、tagName=null；promptRoutes 为空。**DB**：无写操作；查询 sms_strategy、sms_template（按 api_code），无 sms_agent_config/sms_template_tag_binding 查询（因 agent_config_id 为空）。 |

---

### 场景 A5：保存编排配置（新建）

| 项目 | 内容 |
|------|------|
| 接口 | `POST /api/v1/agent-config` |
| 入参 | Body：strategyId（必填）、initialEngineTemplateId、各 prompt、mockVariable、promptRoutes（四类）、**bindings 必填**（可为 [] 或含 engineTemplateId+tagName+tagSource 的列表） |
| 预期 | **返回**：code="1"，data 含 id（新编排 id）、strategyId、bindings 等。**DB**：① `sms_agent_config` 新增 1 条（initial_template_id 等）；② `sms_agent_prompt_route` 按 promptRoutes 插入多条（agent_config_id=新 id）；③ `sms_template_tag_binding` 先物理删除该 config 下旧绑定再按 bindings 全量插入；④ `sms_strategy` 更新 1 条：SET agent_config_id=新 id，is_effective=1，**is_delete=0**，update_time=NOW() WHERE id=strategyId；⑤ 可选 sms_agent_config_snapshot 写入快照。 |

---

### 场景 A5-异常：保存时 bindings 为 null

| 项目 | 内容 |
|------|------|
| 接口 | `POST /api/v1/agent-config` |
| 入参 | Body：strategyId 有值，**bindings 为 null** |
| 预期 | **返回**：code="0"，message 含「bindings不能为null」。**DB**：无任何写操作。 |

---

## 三、流程 B：复制已有策略并编辑编排

### 场景 B1：获取商户下拉 — 同 A1

### 场景 B2：获取源策略选项

| 项目 | 内容 |
|------|------|
| 接口 | `GET /api/v1/strategies/source-options?apiCode=3700001` |
| 入参 | Query：apiCode（必填） |
| 预期 | **返回**：code="1"，data 为同 api_code 且 is_effective=1 的策略列表。**DB**：无写操作；查询 `sms_strategy` WHERE api_code=? AND is_effective=1 AND is_delete=0。 |

---

### 场景 B3：生成策略编号 — 同 A2

### 场景 B4：复制策略

| 项目 | 内容 |
|------|------|
| 接口 | `POST /api/v1/strategies` |
| 入参 | Body：strategyCode、apiCode、strategyName、userType、**sourceStrategyId**（B2 某条 id） |
| 预期 | **返回**：code="1"，data 含 id、**agentConfigId 有值**、strategyCode 等。**DB**：① 查询 sms_strategy(id=sourceStrategyId)、sms_agent_config(源 agent_config_id)、sms_template_tag_binding(源)、sms_agent_prompt_route(源)；② sms_agent_config 新增 1 条（复制源）；③ sms_template_tag_binding 新增多条（agent_config_id=新 config id）；④ sms_agent_prompt_route 新增多条；⑤ sms_strategy 新增 1 条：agent_config_id=新 config id，is_effective=1，is_delete=0。 |

---

### 场景 B5：按编排ID加载（有编排）

| 项目 | 内容 |
|------|------|
| 接口 | `GET /api/v1/agent-config/<B4 的 data.agentConfigId>` |
| 入参 | 路径：agentConfigId |
| 预期 | **返回**：code="1"，data 含完整编排字段及 templates（已绑定项 selected=true、tagName 有值）。**DB**：无写操作；查询 sms_agent_config、sms_strategy(反查 api_code)、sms_template、sms_template_tag_binding、sms_agent_prompt_route。 |

---

### 场景 B6：保存编排配置（更新）

| 项目 | 内容 |
|------|------|
| 接口 | `POST /api/v1/agent-config` |
| 入参 | Body：id=B4 的 agentConfigId，strategyId，其余同 A5，bindings 必填 |
| 预期 | **返回**：code="1"，data.id 不变。**DB**：① sms_agent_config 更新 1 条；② sms_agent_prompt_route 先物理删除该 config 下全部再按 DTO 全量插入；③ sms_template_tag_binding 先物理删除再全量插入；④ sms_strategy 更新 agent_config_id/is_effective/is_delete=0/update_time；⑤ 可选快照表新增 1 条。 |

---

## 四、流程 C：查看/编辑已有策略的编排

### 场景 C1：策略列表

| 项目 | 内容 |
|------|------|
| 接口 | `GET /api/v1/strategies?current=1&size=10` |
| 入参 | Query：apiCode、keyword、current、size 可选 |
| 预期 | **返回**：code="1"，data 为 PageResult（records、total、current、size、pages）。**DB**：无写操作；查询 sms_strategy 分页（is_delete=0）、sms_api_code_config 关联商户名。 |

---

### 场景 C2：按策略ID或编排ID加载 — 同 A4/B5

### 场景 C3：保存编排 — 同 A5/B6

---

## 五、流程 D：编排页内辅助操作

### 场景 D1：生成业务规则

| 项目 | 内容 |
|------|------|
| 接口 | `POST /api/v1/agent-config/generate-business-rule` |
| 入参 | Body：ruleGenPrompt（必填）、bindings（必填非空），agentConfigId 可选 |
| 预期 | **返回**：code="1"，data 为业务规则字符串。**DB**：可选写 sms_llm_log（prompt_type=RULE_GEN）；不写 sms_agent_config/sms_template_tag_binding。 |

---

### 场景 D2：AI 打标

| 项目 | 内容 |
|------|------|
| 接口 | `POST /api/v1/agent-config/ai-tag` |
| 入参 | Body：taggingPrompt（必填）、bindings（必填）；仅 tagName 为空的项参与打标 |
| 预期 | **返回**：code="1"，data 含 summary、model、parsed（engineTemplateId、tagName）。**DB**：可选写 sms_llm_log（TAGGING）；不写 sms_template_tag_binding。无待打标项时 code="0"。 |

---

### 场景 D3：调试沙箱

| 项目 | 内容 |
|------|------|
| 接口 | `POST /api/v1/agent-config/debug-sandbox` |
| 入参 | Body：agentConfigId（必填），userInput、mockVariable 可选 |
| 预期 | **返回**：code="1"，data 含 selectedEngineTemplateId、llmThought。**DB**：可选写 sms_llm_log（DECISION）；不写业务表。 |

---

## 六、流程 E：默认配置（查询与修改）

> 表：`sms_agent_default_config`（id、api_code、key、value、extend、is_delete、create_time、update_time）。  
> 用途：存储 AI 默认提示词等，key 如 DECISION、TAGGING、RULE_GEN、SUMMARY。api_code 为空表示全局默认。

### 场景 E1：查询默认配置列表

| 项目 | 内容 |
|------|------|
| 接口 | `GET /api/v1/default-config` |
| 入参 | 无 |
| 预期 | **返回**：code="1"，data 为列表，每项含 id、apiCode、key、value、extend。**DB**：无写操作；查询 `sms_agent_default_config` WHERE is_delete=0，按 key 升序。 |

---

### 场景 E2：按 key 批量更新默认配置

| 项目 | 内容 |
|------|------|
| 接口 | `PUT /api/v1/default-config` |
| 入参 | Body：`items` 数组，每项 `key`、`value` 必填（已存在的 key，不新增键）。 |
| 示例 | `{"items":[{"key":"SUMMARY","value":"# 对话总结\n..."},{"key":"DECISION","value":"..."}]}` |
| 预期 | **返回**：code="1"，data 为更新后的**全量**列表。**DB**：仅 UPDATE 已存在 key；不 INSERT。 |

---

### 场景 E2-异常：items 中 key 不存在或重复

| 项目 | 内容 |
|------|------|
| 接口 | `PUT /api/v1/default-config` |
| 入参 | items 含表中不存在的 key，或同一 key 出现两次 |
| 预期 | **返回**：code="0"，message 含「不存在的配置键」或「重复的 key」。**DB**：事务回滚，无有效写入。 |

---

### 场景 E2-异常：参数校验

| 项目 | 内容 |
|------|------|
| 接口 | `PUT /api/v1/default-config` |
| 入参 | items 为空，或某项缺 key/value |
| 预期 | **返回**：code="100003"，message 含校验信息。**DB**：无写操作。 |

---

## 七、其他单接口场景（含 DB 说明）

| 场景 | 接口 | 入参 | 预期（返回 + DB） |
|------|------|------|-------------------|
| 策略详情 | GET /api/v1/strategies/{strategyCode} | 路径 strategyCode | code="1" 返回策略 VO；**DB**：查 sms_strategy、sms_api_code_config。不存在 code="0"，无写操作。 |
| 源策略 apiCode 为空 | GET /api/v1/strategies/source-options | 不传 apiCode | code="100003"；**DB**：无写操作。 |
| 创建策略-源策略不存在 | POST /api/v1/strategies | sourceStrategyId 不存在的 id | code="0"；**DB**：无写操作（校验失败未落库）。 |
| 加载编排-策略不存在 | GET /api/v1/agent-config/load?strategyId=99999 | strategyId 不存在 | code="0"；**DB**：无写操作。 |
| 保存编排-缺少 strategyId | POST /api/v1/agent-config | Body 无 strategyId | code="100003"；**DB**：无写操作。 |

---

## 八、建议执行顺序（覆盖所有场景）

1. **E1/E2/E3**（默认配置）→ 可选先造数再跑策略/编排。
2. **A1→A2→A3→A4→A5**（含 A5-异常）→ 可选 D1、D2、D3。
3. **B1→B2→B3→B4→B5→B6**（依赖已有 is_effective=1 策略）。
4. **C1→C2→C3**。
5. 按需补充「七、其他单接口场景」。

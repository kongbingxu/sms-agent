# 用户与商户 apicode 接口文档

## 一、概述

- **规则依据**：[用户与商户apicode功能规则.md](./用户与商户apicode功能规则.md)
- **基础路径**：`/api/v1/user-apicode`
- **数据表**：`sms_user_apicode`
- **统一响应**：`ApiResult<T>`（与商户管理等模块一致）。

| 字段    | 类型   | 说明 |
|---------|--------|------|
| code    | String | `1` 成功；`0` 业务失败；`100003` 参数校验失败；`500` 系统异常 |
| message | String | 提示信息 |
| data    | T      | 业务数据 |

- **会话与鉴权（当前实现）**：本组接口**不在服务层校验**「仅本人 / 超级管理员」；谁可以调用由**网关、Session 拦截器或上层系统**统一控制。若请求经过 Session 且 `ThreadContextInfo` 中有用户，保存时 `create_en` / `update_en` 会取当前用户 `userName`；否则为 `system`。查询接口**不依赖**登录态即可返回数据（仍建议生产环境在网关侧做鉴权）。

---

## 二、实现约定（与后端一致）

1. **`api_code` 格式**：**单个** apicode，或**多个 apicode 英文逗号分隔**（如 `API_001,API_002`）；保存前会 trim 各段并去掉空段，再存库。
2. **已逻辑删除行**：若该 `user_id` 仅存在 `is_delete=1` 的历史行，采用**复活并更新**（将 `is_delete` 置 `0` 并写入新 `api_code` 等），不新插行，避免与唯一索引 `uk_user_id` 冲突。
3. **并发插入**：并发下可能触发唯一键冲突，服务端会捕获后改为更新/复活路径；仍失败时返回「保存失败，请重试」。

---

## 三、接口列表

| 序号 | 方法 | 路径 | 说明 |
|------|------|------|------|
| 1 | GET | /api/v1/user-apicode | 按用户 ID 查询绑定 |
| 2 | PUT | /api/v1/user-apicode | 保存绑定（无则插、有则更） |

---

## 四、接口说明

### 4.1 查询用户 apicode 绑定

- **请求**：`GET /api/v1/user-apicode?userId={userId}`
- **Query 参数**：

| 参数   | 类型 | 必填 | 说明 |
|--------|------|------|------|
| userId | Long | 是   | 用户中心用户 ID |

- **成功**：`code=1`；有绑定则 `data` 为 `UserApicodeVO`；**无未删除绑定**时 `data` 为 `null`（仍视为成功）。
- **失败示例**：`userId` 缺失等业务/参数问题 → 按全局异常与校验返回（如 `code=100003` 或 `code=0`）。

**UserApicodeVO 字段：**

| 字段       | 类型          | 说明 |
|------------|---------------|------|
| id         | Long          | 主键 |
| userId     | Long          | 用户 ID |
| apiCode    | String        | apicode（逗号分隔或多个合一串） |
| extend     | String        | 扩展 |
| createEn   | String        | 创建人用户名 |
| updateEn   | String        | 更新人用户名 |
| createTime | LocalDateTime | 创建时间 |
| updateTime | LocalDateTime | 更新时间 |

---

### 4.2 保存用户 apicode 绑定

- **请求**：`PUT /api/v1/user-apicode`
- **Body**：JSON，`UserApicodeSaveDTO`

| 字段                   | 类型    | 必填 | 说明 |
|------------------------|---------|------|------|
| userId                 | Long    | 是   | 用户中心用户 ID |
| apiCode                | String  | 是   | 见上文格式约定 |
| extend                 | String  | 否   | 扩展；**不传**则更新时**不修改**原 `extend` |

- **行为**：
  - 无未删除记录且无历史行 → **插入**；
  - 有未删除记录 → **更新** `api_code`（及 `update_en`、时间）；`extend` 仅当入参传入时更新；
  - 仅存在已删除记录 → **复活**并更新（见第二节约定）。
- **审计**：`create_en` / `update_en` 使用 `ThreadContextInfo` 当前用户 `userName`；无用户上下文时为 `system`。
- **成功**：`code=1`，`data` 为最新 `UserApicodeVO`。
- **失败**：参数校验失败 → `code=100003`；业务失败（如 `userId`/`apiCode` 不合法、并发保存失败等）→ `code=0`。

---

## 五、错误与联调说明

- 保存接口**不**校验 apicode 是否已在 `sms_api_code_config` 中配置；若业务需要一致性，请在上游或定时任务中约束。
- 用户 ID 类型与表字段一致为数值型；用户中心 `SmsAgentUserInfo.id` 为 `Integer` 时，前端传参仍用数字即可（如 `123`）。
- **安全建议**：当前服务层不按 `userId` 与登录用户比对；若需「只能查/改自己」，请在启用 `SessionInterceptor` 后于 Controller/AOP 或网关补充校验。

---

## 六、调用案例（完整路径）

> 约定环境：`http://localhost:19628`

### 6.1 查询绑定

- **完整请求路径**：`GET http://localhost:19628/api/v1/user-apicode?userId=10001`

```bash
curl -X GET "http://localhost:19628/api/v1/user-apicode?userId=10001"
```

### 6.2 保存绑定

- **完整请求路径**：`PUT http://localhost:19628/api/v1/user-apicode`

```bash
curl -X PUT "http://localhost:19628/api/v1/user-apicode" \
  -H "Content-Type: application/json" \
  -d '{
    "userId": 10001,
    "apiCode": "API_001"
  }'
```

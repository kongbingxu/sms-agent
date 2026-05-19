---
name: 用户与商户apicode关系开发计划
overview: 依据 [.cursor/docs/auth/用户与商户apicode功能规则.md](.cursor/docs/auth/用户与商户apicode功能规则.md)，在 sms-agent 落地「用户 ↔ sms_user_apicode」查询/保存及登录回填；本文件已按**当前仓库代码**整理为交付说明与维护入口。
todos: []
isProject: false
---

# 用户与商户 apicode 关系开发计划（已交付 / 与实现对齐）

## 依据与范围

- **业务规则**：[.cursor/docs/auth/用户与商户apicode功能规则.md](.cursor/docs/auth/用户与商户apicode功能规则.md)
- **接口说明**：[.cursor/docs/auth/用户与商户apicode接口文档.md](.cursor/docs/auth/用户与商户apicode接口文档.md)
- **Cursor 规则（薄层）**：[.cursor/rules/auth/用户与商户apicode功能.mdc](.cursor/rules/auth/用户与商户apicode功能.mdc)
- **数据表**：`sms_user_apicode`；实体 [SmsUserApicode](sms-agent-common/src/main/java/com/br/sms/agentcommon/entity/SmsUserApicode.java)

---

## 一、当前实现摘要

### 1.1 HTTP 接口

- **Controller**：[UserApicodeController](sms-agent-web/src/main/java/com/br/sms/agentweb/controller/UserApicodeController.java)
  - `GET /api/v1/user-apicode?userId=`：查询未删除绑定，`data` 可为 `null`
  - `PUT /api/v1/user-apicode`：保存（无则插、有则更 `api_code` 等，见下）
- **响应**：统一 `ApiResult<T>`，风格对齐 [MerchantController](sms-agent-web/src/main/java/com/br/sms/agentweb/controller/MerchantController.java)

### 1.2 服务层

- **接口 / 实现**：[UserApicodeService](sms-agent-web/src/main/java/com/br/sms/agentweb/service/UserApicodeService.java)、[UserApicodeServiceImpl](sms-agent-web/src/main/java/com/br/sms/agentweb/service/impl/UserApicodeServiceImpl.java)
- **查询**：`LambdaQueryWrapper` + `user_id` + 逻辑删除过滤 + `ORDER BY id DESC LIMIT 1`
- **更新**：`LambdaUpdateWrapper`，**仅更新** `api_code`、`update_en`、`update_time`（不整实体 `updateById`，避免误改其他列）
- **插入**：写 `user_id`、`api_code`、`create_en`、`update_en`、`is_delete=0`，并显式设置 `create_time`、`update_time`
- **并发唯一键**：`insert` 捕获 `DuplicateKeyException` → `BusinessException("保存失败，请刷新后重试")`（不重试转更新）
- **鉴权**：服务层**不**校验「本人 / 超级管理员」；由网关或 Session 拦截器负责（见接口文档）
- **操作人**：`resolveOperatorEn()` 从 `ThreadContextInfo` 取 `userName`，无则 `null`

### 1.3 DTO

- **保存**：[UserApicodeSaveDTO](sms-agent-web/src/main/java/com/br/sms/agentweb/dto/UserApicodeSaveDTO.java) — `userId`（`@NotNull`）、`apiCode`（无 `@NotBlank`，空值由库/业务自行承担）
- **展示**：[UserApicodeVO](sms-agent-web/src/main/java/com/br/sms/agentweb/dto/UserApicodeVO.java)

### 1.4 登录回填 apicode

- **实现**：[AuthServiceImpl](sms-agent-web/src/main/java/com/br/sms/agentweb/service/impl/AuthServiceImpl.java) 在解析 `LoginResponse` 前，若 `user.getId()` 非空，调用 `userApicodeService.getByUserId`；命中则 `user.setApiCode(...)`，再组装 `SmsAgentUserDetail` 写入 Redis

### 1.5 数据访问层

- **Mapper**：[SmsUserApicodeMapper](sms-agent-common/src/main/java/com/br/sms/agentcommon/mapper/SmsUserApicodeMapper.java) 仅继承 `BaseMapper`，**无**自定义方法
- **XML**：[SmsUserApicodeMapper.xml](sms-agent-common/src/main/resources/mapper/SmsUserApicodeMapper.xml) 当前无自定义 SQL（占位注释）

---

## 二、与《功能规则》文档的差异提示（维护时注意）

规则文档中部分条目（如「复活已删除行」「api_code 逗号规范化」「extend 入参」等）与**当前代码**可能不完全一致。后续若产品要恢复某条能力，应：

1. 先改 [.cursor/docs/auth/用户与商户apicode功能规则.md](.cursor/docs/auth/用户与商户apicode功能规则.md) 第六节等约定；
2. 再改代码与 [.cursor/docs/auth/用户与商户apicode接口文档.md](.cursor/docs/auth/用户与商户apicode接口文档.md)；
3. 同步 [.cursor/rules/auth/用户与商户apicode功能.mdc](.cursor/rules/auth/用户与商户apicode功能.mdc)。

---

## 三、联调与示例

- 接口文档 **第六节** 含完整 URL 示例（当前约定 host：`http://localhost:19628`）。
- **Swagger**：`UserApicodeController` 的 `@Operation` 若仍写「extend 可选」，与当前 `UserApicodeSaveDTO` 不一致时可按需改掉（纯文档字符串）。

---

## 四、可选后续

- 保存前对 `apiCode` 做非空/格式校验（与前端约定一致）
- 服务层或网关恢复「仅本人可操作」等鉴权
- 若存在「仅逻辑删除历史行」需再绑定：需产品定策略（复活 / 物理删 / 改唯一索引设计）后再开发

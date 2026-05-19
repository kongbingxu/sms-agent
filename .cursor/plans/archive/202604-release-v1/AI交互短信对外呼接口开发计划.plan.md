---
name: AI交互短信对外呼接口开发计划
overview: 在保持 [AI交互短信对外呼接口文档](.cursor/docs/outbound/AI交互短信对外呼接口文档.md) 与 [OutboundOpenApiController](sms-agent-web/src/main/java/com/br/sms/agentweb/controller/OutboundOpenApiController.java) 路径/入参/返参一致的前提下，将三个接口从联调占位改为真实落库逻辑；**不修改** [SmsTaskService](sms-agent-web/src/main/java/com/br/sms/agentweb/service/SmsTaskService.java) 与 [SmsTaskServiceImpl](sms-agent-web/src/main/java/com/br/sms/agentweb/service/impl/SmsTaskServiceImpl.java)，开放域能力集中在 `OutboundOpenApiService` 及 Mapper。
todos:
  - id: outbound-service
    content: 新增 OutboundOpenApiService/Impl：策略查询、任务创建、案件批量导入；固定审计人、不依赖 ThreadContextInfo
    status: completed
  - id: task-create-rules
    content: 创建任务：REALTIME、startTime=now、解析 endTime、strategyId 解析为 Long；不落库 extend（外呼可选字段仅文档兼容）
    status: completed
  - id: case-import-log
    content: 案件导入：encrypt=log、telOpt 映射、insertBatch；在 Outbound 内自建 total_cases 刷新（不调 SmsTaskService）
    status: completed
  - id: controller-wire
    content: OutboundOpenApiController 注入 Service 并移除 stub；统一异常→ApiResult
    status: completed
  - id: tel-opt-util
    content: common 侧 TelOperatorUtil 仅供开放接口（或新代码）使用；SmsTaskServiceImpl 保持自有 operatorToCode，不改为调用工具类
    status: completed
isProject: false
---

# AI交互短信对外呼接口开发计划

## 背景与现状

- 接口契约见 [.cursor/docs/outbound/AI交互短信对外呼接口文档.md](.cursor/docs/outbound/AI交互短信对外呼接口文档.md)：`GET /api/outbound/v1/strategies`、`POST .../tasks`、`GET .../tasks/status`、`POST .../cases`。
- 控制器 [OutboundOpenApiController.java](sms-agent-web/src/main/java/com/br/sms/agentweb/controller/OutboundOpenApiController.java) 委托 [OutboundOpenApiService](sms-agent-web/src/main/java/com/br/sms/agentweb/service/OutboundOpenApiService.java) 落库，与文档一致。
- 领域模型已具备：`SmsStrategy.isEffective`、`SmsTask.taskType` / `startTime` / `endTime`、`SmsCase.encrypt` / `phone` / `orgPhone` 等；批量插入见 [SmsCaseMapper.xml](sms-agent-common/src/main/resources/mapper/SmsCaseMapper.xml) 的 `insertBatch`。
- **约束（硬边界）**：
  - 开放接口 **无控制台用户上下文**，不可调用依赖 `AuditUserNames.getUserName()` → `ThreadContextInfo.getUser()` 的控制台任务创建/导入路径。
  - **不得修改** [SmsTaskService.java](sms-agent-web/src/main/java/com/br/sms/agentweb/service/SmsTaskService.java) 与 [SmsTaskServiceImpl.java](sms-agent-web/src/main/java/com/br/sms/agentweb/service/impl/SmsTaskServiceImpl.java)（不增删接口方法、不改其实现与私有方法结构）。`total_cases` 刷新、运营商中文映射等与控制台重复的逻辑，在 **Outbound 实现类内自建** 或通过 **仅被开放接口引用的 common 工具** 完成，且 **不** 要求控制台代码改为调用该工具。

## 数据权限说明

[DataPermissionInterceptor](sms-agent-common/src/main/java/com/br/sms/agentcommon/mysqlInterceptor/DataPermissionInterceptor.java) 仅在「Mapper 带 `@AddDataAuth` **且** `ThreadApicodeInfo` 有值」时追加 `api_code in (...)`。开放 Controller **不加** `@AddDataAuthBusiness`，策略列表在 [OutboundOpenApiServiceImpl](sms-agent-web/src/main/java/com/br/sms/agentweb/service/impl/OutboundOpenApiServiceImpl.java) 内用 `LambdaQueryWrapper` 显式 `.eq(SmsStrategy::getApiCode, apiCode)`，**必须用请求中的 `apiCode` 入参**，避免误查全库；`is_delete = 0` 由 [BaseEntity](sms-agent-common/src/main/java/com/br/sms/agentcommon/common/BaseEntity.java) 的 `@TableLogic` 在 `selectList` 时自动追加。

`SmsTaskMapper.selectTaskPage` 带 `@AddDataAuth`，但 **MyBatis-Plus `BaseMapper` 的 `selectById` / `insert` 不在 `SmsTaskMapper` 上声明**，开放接口用 `taskMapper.selectById`、`taskMapper.insert` 一般 **不会**被该拦截器改写；案件写入使用无 `@AddDataAuth` 的 `insertBatch`。

## 实现方案

### 1. 新增 `OutboundOpenApiService`（独立 Service）

在 `sms-agent-web` 增加接口 + 实现类（`OutboundOpenApiService` / `OutboundOpenApiServiceImpl`），由 [OutboundOpenApiController](sms-agent-web/src/main/java/com/br/sms/agentweb/controller/OutboundOpenApiController.java) 注入调用，**Controller 只做参数校验与 `ApiResult` 封装**。

审计字段：开放接口统一写入固定操作人，例如 `create_en` / `update_en` = `"outbound-open-api"`，**不调用** `AuditUserNames`。

**不注入** `SmsTaskService` 用于刷新 `total_cases`（避免扩展控制台接口契约）；在 `OutboundOpenApiServiceImpl` 内注入 `SmsTaskMapper` + `SmsCaseMapper` 完成同等更新。

### 2. 查询有效策略 `GET /strategies`

- 使用 MyBatis-Plus `LambdaQueryWrapper<SmsStrategy>` + `strategyMapper.selectList`：`.eq(SmsStrategy::getApiCode, apiCode)`、`.eq(SmsStrategy::getIsEffective, 1)`（EffectiveStatusEnum）、`.orderByDesc(SmsStrategy::getUpdateTime)`。语义与控制台「有效策略」一致：`is_delete = 0`（`@TableLogic`）且 `is_effective = 1` 且 `api_code = ?`。
- 映射为 `List<OutboundEffectiveStrategyOptionVO>`：`id` 用 `String.valueOf(strategy.getId())`，`strategyName`、`userType` 取自实体。
- 失败场景：`apiCode` 空已由 Controller处理；查询结果为空返回成功 + 空数组即可（与文档示例不冲突）。

### 3. 查询任务状态 `GET /tasks/status`

- **路径**：`/api/outbound/v1/tasks/status`，Query：`taskId`（必填）、`apiCode`（可选）。
- **查库**：`taskMapper.selectById`；任务不存在时 **仍返回** `ApiResult.success`，`data.taskStatus=null`、`available=false`、`message=任务不存在`（不抛业务异常）。
- **非法 taskId**：非数字等解析失败抛 `BusinessException("taskId格式错误")`（与 `importCases` 一致），由全局异常处理映射为失败 `ApiResult`；`taskId` 空由Controller返回 `100003`。
- **可用性**：`taskStatus` 为 `1`（未启动）或 `2`（运行中）时 `available=true`；其余为 `false`。
- **message**：`1`→未启动，`2`→运行中，`3`→任务已结束（文档示例用语），`4`/`5`→与 [TaskStatusEnum](sms-agent-common/src/main/java/com/br/sms/agentcommon/common/enums/TaskStatusEnum.java) 的 `desc` 一致。

### 4. 创建任务 `POST /tasks`

与文档及明确要求对齐：


| 项    | 实现要点                                                                                      |
| ---- | ----------------------------------------------------------------------------------------- |
| 任务类型 | `TaskTypeEnum.REALTIME.getCode()`（1）                                                      |
| 开始时间 | `LocalDateTime.now()`（创建时刻），**不依赖**请求体传开始时间                                               |
| 截止时间 | 解析 `endTime`（`yyyy-MM-dd HH:mm:ss`），解析失败返回明确业务错误码/文案（与现有 `ApiResult.fail` 风格一致）           |
| 策略   | 将 `strategyId` 解析为 `Long`                                                                 |
| 外呼关联 | 文档可选字段 `outboundTaskName`、`outboundTaskId` 可出现在请求体；**开放实现不写入** `sms_task.extend`（保持 null） |


插入 `SmsTask`：`status` 与控制台创建一致用 `TaskStatusEnum.NOT_STARTED`；`totalCases` 初始 0；`createTime`/`updateTime` 由库或代码与现有模块一致。

响应：`OutboundOpenTaskCreateResponse` 的 `id` 为 **插入后主键的字符串形式**

### 5. 案件数据导入 `POST /cases`

- 校验 `taskId` 可解析为 `Long`；`taskMapper.selectById` 存在；导入体无 `apiCode` 时，以任务上 `apiCode` 为准写入 `SmsCase.apiCode`。
- 批量：`caseList` 已用 `@Size(max=500)`；组装 `List<SmsCase>` 后调用 `caseMapper.insertBatch`（条数 ≤500 时可单次批量）。
- **加密方式**：每条 `encrypt` 固定为 `EncryptModeEnum.LOG.getCode()`（`log`）；`phone` **原样入库**（文档约定下游已传 log 密文）；`orgPhone` 存原文。
- **运营商**：请求为中文名称（如「移动」），映射为 `tel_opt` 整型 + `tel_opt_name` 字符串。
- **归属地**：文档已要求 `province`、`regLocation` 入参，**不再**调用 `phoneLocationApiClient`（与 Excel 导入路径区分）。
- 案件状态：默认 `CaseStatusEnum.PENDING`；若后续需对明文/密文做一致性校验，可作为增强项（非文档硬性要求）。
- **total_cases 更新**：在 `OutboundOpenApiServiceImpl` 内实现私有方法（如 `refreshTaskTotalCasesForOutbound`）：`caseMapper.selectCount(task_id)` 后 `taskMapper.updateById` 写回 `total_cases`，`update_en` 固定为 `outbound-open-api`。**禁止**为达成此目的修改 `SmsTaskService` / `SmsTaskServiceImpl`。

### 6. 异常与返回格式

- Service 层抛 `BusinessException`（或项目统一业务异常），由现有全局异常处理器映射为 `ApiResult`，`code`/`message` 与文档「失败响应」及控制台接口习惯一致。
- 日志：继续遵守项目约定，使用 `log.warn` / `log.error`（含关键业务 id、条数，避免打印完整手机号明文）。

### 7. 非功能项（可选后续）

- 开放接口 **鉴权**（网关签名、IP 白名单、独立 appKey）：文档未定义，计划中不实现则需在联调说明中注明依赖网关层防护。
- **可选校验**：`phone` 与 `orgPhone` 是否满足 `BrCipherMaker` 编解码一致，用于提前发现下游传错。

## 涉及文件（预期）


| 动作      | 文件                                                                                                                                                                                                                 |
| ------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| 改       | [OutboundOpenApiController.java](sms-agent-web/src/main/java/com/br/sms/agentweb/controller/OutboundOpenApiController.java) — 委托 Service，去掉 stub                                                                   |
| 增       | `OutboundOpenApiService.java`、`OutboundOpenApiServiceImpl.java`                                                                                                                                                    |
| 可选      | [TelOperatorUtil.java](sms-agent-common/src/main/java/com/br/sms/agentcommon/util/TelOperatorUtil.java) — 仅开放接口使用，**不**改 `SmsTaskServiceImpl`                                                                      |
| **禁止改** | [SmsTaskService.java](sms-agent-web/src/main/java/com/br/sms/agentweb/service/SmsTaskService.java)、[SmsTaskServiceImpl.java](sms-agent-web/src/main/java/com/br/sms/agentweb/service/impl/SmsTaskServiceImpl.java) |
| 一般不改    | [SmsStrategyMapper.xml](sms-agent-common/src/main/resources/mapper/SmsStrategyMapper.xml)（控制台等仍用 `selectEffectiveOptions`；开放 `GET /strategies` 走 Wrapper，不依赖该 XML）                                                 |


## 验证建议

- 单测或集成测试：`strategies` 在指定 `apiCode` 下仅返回 `is_effective=1`；`tasks` 落库后 `task_type=1` 且 `start_time` 与创建时间在秒级合理范围内；`tasks/status` 存在/不存在、`apiCode` 可选校验与 `available`/`message` 与文档一致；`cases` 落库后 `encrypt=log` 且 `total_cases` 递增。
- 手工联调：按文档三段式「查策略 → 建任务 → 导案件」走通，并用任务模块现有能力验证案件可被后续作业消费（若环境已接通）。

```mermaid
sequenceDiagram
participant Client
participant OutboundApi as OutboundOpenApiController
participant Svc as OutboundOpenApiService
participant DB as DB

Client->>OutboundApi: GET strategies apiCode
OutboundApi->>Svc: listEffectiveStrategies
Svc->>DB: selectList(LambdaQueryWrapper 有效策略条件)
DB-->>Svc: rows
Svc-->>OutboundApi: VO list

Client->>OutboundApi: POST tasks
OutboundApi->>Svc: createTask REALTIME start=now
Svc->>DB: insert sms_task
DB-->>Svc: id
Svc-->>OutboundApi: id apiCode taskName

Client->>OutboundApi: GET tasks/status
OutboundApi->>Svc: getTaskStatus
Svc->>DB: selectById sms_task
DB-->>Svc: task
Svc-->>OutboundApi: OutboundOpenTaskStatusVO

Client->>OutboundApi: POST cases
OutboundApi->>Svc: importCases encrypt=log
Svc->>DB: load task insertBatch sms_case update total_cases
```




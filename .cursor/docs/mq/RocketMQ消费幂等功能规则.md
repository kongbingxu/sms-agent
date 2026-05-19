# RocketMQ 消费幂等（DB 表 + Spring AOP）

本规则为 **sms-agent** 内「业务消息幂等」的完整约定，供实现与 Code Review 使用。表结构以 [数据库设计](../数据库设计.md) 中 `sms_mq_idempotent` 为准；需求变更时同步修改本文件与数据库设计。

## 一、目标与边界

- **目标**：同一业务语义在 MQ **重试、多实例并发** 下最多生效一次；未完成消费可再次执行业务；已完成则短路为成功，避免重复副作用。
- **手段**：消息体携带全局唯一 **`idempotentKey`（Long）**；消费前写入幂等表，依赖 **`idempotent_key` 唯一约束** 与切面编排。
- **边界**：本规则**不**描述其它中间件或「物理消息维度」的去重；仅覆盖 **`sms_mq_idempotent` + 注解切面 + 消费入口上下文**。

## 二、数据表与字段约定

### 2.1 表名

`sms_mq_idempotent`（COMMENT：MQ 幂等表）

### 2.2 DDL 权威来源

与 [数据库设计](../数据库设计.md) 中 `CREATE TABLE sms_mq_idempotent` **逐字一致**。实现代码（实体字段、Mapper 列名）须与该 DDL 对齐。

### 2.3 字段语义（实现与排障依据）

| 字段 | 说明 |
|------|------|
| `id` | 主键，自增 |
| `idempotent_key` | 业务幂等键，**全局唯一**；与消息 JSON 根节点字段对应（默认名见下文注解） |
| `api_code` | 商户等业务维度；可在消费逻辑中写入上下文，**业务成功返回后**由切面与 `is_finished` 一并更新落库 |
| `tag` | RocketMQ Tag；在消费入口写入上下文，插入/更新时落库，便于排查 |
| `is_finished` | `0` 未完成，`1` 已完成 |
| `is_delete` | 与全库一致：**0 正常，1 删除**。逻辑删除字段名**必须为 `is_delete`**（与 `BaseEntity` / MyBatis-Plus `@TableLogic` 一致） |
| `extend` | 扩展 JSON 字符串（长度以 DDL 为准） |
| `create_date` | **消费落库日**，格式 **yyyymmdd（int）**；取**首次插入幂等记录时**的消费端日期（通常为 `LocalDate.now()` 格式化为 int），**非**消息业务日、非生产者时钟 |
| `create_time` / `update_time` | 与项目统一：**DEFAULT CURRENT_TIMESTAMP**，`update_time` **ON UPDATE CURRENT_TIMESTAMP**；可与 MyBatis-Plus 填充并存 |

### 2.4 索引与约束

- **必须**：`UNIQUE KEY uk_idempotent_key (idempotent_key)`。切面依赖**插入唯一冲突**分支；缺失则幂等失效。

### 2.5 表数据生命周期

- 正常幂等流程**不**对幂等行做逻辑删除；`is_delete` 恒为 `0`。
- 若未来需清理历史数据，走独立运维/归档策略，**不在**消费主路径调用 `deleteById` 类逻辑删除（避免与唯一键、重试语义纠缠）。

## 三、核心流程（切面逻辑）

与实现类注释保持一致，顺序如下：

1. **前置**：解析消息体 JSON 根节点的幂等字段（Long）；按 `idempotent_key` **插入**一行，`is_finished = 0`，`is_delete = 0`，写入 `tag`、当前上下文中的 `api_code`（可为 null）、`create_date`（消费落库日）、必要时 `extend`。
2. **唯一键冲突**：捕获**重复键**异常后查询已存在记录：
   - `is_finished = 1`：**视为已处理完成**，不再执行业务方法，向消费封装返回**成功**（与下游约定的「短路成功」形态一致，见第七节）。
   - `is_finished = 0`：**视为上次未完成**（宕机、异常等），使用已有记录主键 `id` **继续执行业务方法**。
3. **后置**：业务方法**正常返回**且判定成功后，更新该记录：`is_finished = 1`，并刷新 `api_code`（取此时上下文中的值）、`update_time` 由库或 MP 维护。
4. **异常**：**不删除**幂等行，保持 `is_finished = 0`，异常向上抛出，由 MQ 重试。

**业务要求**：在标记完成前，业务须**可重入**或副作用具备其它幂等保护；否则 `is_finished = 0` 路径重复执行可能产生重复外部调用。

## 四、消息与代码约定

### 4.1 生产者

- 发送前为**每条业务消息**生成全局唯一 `Long` 型幂等键，写入 **JSON 根节点**（字段名默认 `idempotentKey`）。
- **同一业务语义**多次投递（重试、重复发布）须使用**同一** `idempotentKey`；**新**业务事件须**新生成**键。
- 若消息会经非 Java 链路透传，注意 JSON 大整数精度；必要时约定该字段以字符串传输并在消费端解析为 Long（本规则默认根节点为数字且由 Java 序列化/反序列化）。

### 4.2 消费者入口（ThreadLocal）

- 在调用带幂等切面的业务前：**设置** MQ Tag 到幂等上下文（如 `MqIdempotentContext.setTag(messageExt.getTags())`）。
- 在合适作用域 **finally 清空**上下文，避免线程池复用串数据（可与 `RocketMqConsumerService` 封装在同一方法内）。

### 4.3 业务方法

- 在需要幂等的方法上使用 **`@MqIdempotent`**（或项目内最终命名）。
- 方法 **第一个参数必须是 `String`**，且为**完整消息体 JSON**；切面从 `joinPoint.getArgs()[0]` 解析幂等字段。
- 若第一个参数不是 `String`（例如直接传 DTO），当前设计下切面**无法**提取幂等键，须走明确的「无幂等键」分支（打 `log.warn` 并拒绝执行业务或按产品约定处理），实现时写清分支行为。
- 可选：注解属性 `idempotentKeyField()` 自定义 JSON 字段名（默认 `idempotentKey`）。
- 解析出 `api_code` 后调用 **`MqIdempotentContext.setApiCode(...)`**，供后置更新。

### 4.4 与现有 `RocketMqConsumerService` 的集成要求

- 当前实现：`consumerRun(MessageExt, Consumer<T>, T)`，仅异常时重投。
- 已实现：封装内 **`MqIdempotentContext.setTag` / `clear`**（`try/finally`），与切面共用同一调用栈。
- 业务方法为 **`void`**（如 `ReplyProcessService#process`）时：幂等「已处理」短路由切面 **正常返回**（返回值为 `null`），不抛异常，MQ 视为消费成功。

## 五、代码落地规划（供后续生成代码时逐项勾选）

以下模块/职责为建议拆分，命名可按项目包规范微调：

| 序号 | 内容 | 建议位置 |
|------|------|----------|
| 1 | 实体 `SmsMqIdempotent` | `sms-agent-common`，字段与表一致；建议继承 `BaseEntity`（含 `id`、`isDelete`→`is_delete`、`createTime`、`updateTime`），并增加 `idempotentKey`、`apiCode`、`tag`、`isFinished`、`extend`、`createDate` |
| 2 | `SmsMqIdempotentMapper` + XML | `sms-agent-common`；插入、按 `idempotent_key` 查询、按主键更新 `is_finished`/`api_code` |
| 3 | `MqIdempotentService` / Impl | 封装插入、冲突后查询、完成更新；内部捕获 `DuplicateKeyException`（或驱动等价异常）并转查询分支 |
| 4 | `MqIdempotentContext` | ThreadLocal：`tag`、`apiCode`；提供 `set`/`get`/`clear` |
| 5 | `@MqIdempotent` | 注解属性：如 `idempotentKeyField` 默认 `"idempotentKey"` |
| 6 | `MqIdempotentAspect` | `@Around` 业务方法，实现第三节流程；**仅** `log.warn` / `log.error`（遵守项目日志规范） |
| 7 | `RocketMqConsumerService` 增强 | 在调用 `Consumer` 前后设置/清理 `MqIdempotentContext` |
| 8 | 消费类 | 如 `UserReplyMQConsumer`：保持 `String msgBody` 传入业务方法；业务方法加注解时首参为该 `String` |

**Spring**：启用 AOP，保证 `MqIdempotentAspect` 被扫描注册（与现有 `sms-agent-task` 启动类包扫描范围一致）。

## 六、日志与告警

- 幂等冲突、无幂等键、更新完成失败等：**`log.warn`**；未预期异常：**`log.error`**。
- 若需告警，与 [告警码说明](../alarm-code.md) 或现有 `AlarmSendCodeEnum` 扩展对齐，避免重复造码。

## 七、实现检查清单

- [x] 表已建，`uk_idempotent_key` 存在；与 [数据库设计](../数据库设计.md) 一致（环境侧执行 DDL）  
- [x] 生产消息 JSON 含 `messageId`、`idempotentKey`（用户回复延时 Topic）  
- [x] 消费入口设置 `tag` 并 `clear` 上下文（`RocketMqConsumerService`）  
- [x] `ReplyProcessServiceImpl#process` 首参 `String`，`@MqIdempotent`  
- [x] `create_date` 为消费落库日 yyyymmdd（切面写入）  
- [x] `is_delete` 与 `BaseEntity` 一致  
- [x] 重复且 `is_finished=1` 时短路成功（`void` 消费不抛异常）  
- [x] 异常路径不删幂等行，`is_finished` 保持 `0`  

## 八、参考（外部仓库思路）

注解 + 切面 + DB 唯一键 + `DuplicateKeyException` 分支的模式可参考兄弟项目中的 `MqIdempotentAspect`、`MqIdempotentService` 实现；落地时以**本文件 + 本仓库数据库设计**为准，不照搬包路径与多表枚举（本系统仅 **`sms_mq_idempotent` 单表**）。

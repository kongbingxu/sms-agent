# RocketMQ 消费幂等 - 测试用例

对应文档：[RocketMQ消费幂等功能规则](../../docs/mq/RocketMQ消费幂等功能规则.md)、[数据库设计](../../docs/数据库设计.md)。

## 场景 1：`MqIdempotentService` 首次插入成功

- 前置条件：库中无该 `idempotent_key`
- 操作：调用插入初始记录（`is_finished=0`，`create_date` 为消费落库日）
- 预期：返回「新插入」且带主键 `id`；Mapper `insert` 调用 1 次

## 场景 2：唯一键冲突且 `is_finished=1`

- 前置条件：已存在 `idempotent_key` 且 `is_finished=1`
- 操作：再次插入或切面冲突后查询
- 预期：判定为「已完成」，不执行业务方法

## 场景 3：唯一键冲突且 `is_finished=0`

- 前置条件：已存在未完成记录（模拟上次异常退出）
- 操作：切面冲突分支
- 预期：执行业务方法；成功后更新 `is_finished=1` 与 `api_code`

## 场景 4：消息体无幂等键（非 JSON 且非纯数字）

- 前置条件：消息体为非法字符串
- 操作：切面解析
- 预期：`log.warn`，抛出异常，由消费封装触发重试（与当前「仅异常重投」一致）

## 场景 5：JSON 消息体解析 `messageId`（用户回复）

- 前置条件：`{"messageId":n,"idempotentKey":n}` 或兼容字段
- 操作：`ReplyProcessServiceImpl#process`
- 预期：与原有锚点加载逻辑一致；`api_code` 写入上下文供后置更新

## 场景 6：生产端延时消息体

- 前置条件：回调成功、开关开启、会话可发 MQ
- 操作：`SmsReplyServiceImpl` 发延时消息
- 预期：payload 为 JSON，含 `messageId` 与 `idempotentKey`（值与接收消息主键一致）

# RocketMQ 消费幂等开发计划

## 背景

- [数据库设计](../docs/数据库设计.md) 已包含 `sms_mq_idempotent`
- 业务规则：[RocketMQ消费幂等功能规则](../docs/mq/RocketMQ消费幂等功能规则.md)

## 任务拆解

1. 公共层：`SmsMqIdempotent` 实体、`SmsMqIdempotentMapper`、`MqIdempotentService`/`Impl`、`MqIdempotentContext`、`@MqIdempotent`、`MqIdempotentAspect`
2. Task：`RocketMqConsumerService` 中 `setTag`/`clear`；`ReplyProcessServiceImpl#process` 加注解并在解析锚点后 `setApiCode`
3. Web：生产端 `UserReplyMqPayload` 增加 `idempotentKey`，延时消息 JSON 序列化
4. 测试：`.cursor/tests/mq` 规格 + `MqIdempotentServiceImplTest`、`MqIdempotentAspectTest`；调整 `ReplyProcessServiceImplTest` / `SmsReplyServiceImplTest`

## 进度

- **Done** — 2026-04-03：完成实体/Mapper/Service/切面/消费封装/生产 JSON/单测与 `mvn test`（sms-agent-web + sms-agent-task）。

## Done 总结

实现基于 DB 唯一键的 MQ 消费幂等：切面先插后执行业务、冲突按 `is_finished` 分支；用户回复 Topic 生产 JSON 含 `messageId`+`idempotentKey`；兼容纯数字消息体解析。

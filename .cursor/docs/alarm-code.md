# 告警码说明（SRE / 开发参考）

## 概述

本服务通过 `AlarmApiClient.sendAlarm(content, title, exceptionCode)` 发送钉钉告警，`exceptionCode` 来自 `AlarmSendCodeEnum`。SRE 可根据 **告警码（code）** 配置不同的告警频率、压制策略和通知对象。

## 数字区间与重要程度

| 首位 | 区间 | 重要程度 | 建议策略 |
|------|------|----------|----------|
| 1 | 1xxxx | 最高，需立即关注 | 立即推送，短压制或不压制 |
| 2 | 2xxxx | 高，页面/操作 | 立即或短压制 |
| 3 | 3xxxx | 中，任务调度 | 阶梯推送或按任务类型压制 |
| 4 | 4xxxx | 中，接口调用 | 最终异常告警，可配置不同压制策略 |
| 5 | 5xxxx | 中，中间件 | 阶梯或压制 |

## 告警码清单

| code | 枚举常量 | 描述 | 出现位置示例 |
|------|----------|------|--------------|
| 10001 | GLOBAL_EXCEPTION | 全局未捕获异常 | GlobalExceptionHandler |
| 10002 | REACH_TEMPLATE_ERROR | 触达模板异常 | FirstReachExecuteServiceImpl |
| 20001 | WEB_OPERATION_ERROR | 页面/接口操作异常 | AgentConfigServiceImpl（编排、规则、打标） |
| 30001 | JOB_EXECUTION_ERROR | 定时任务执行异常 | FirstReachJob、SummaryJob、TemplateAndModelFetchJob |
| 30002 | TEMPLATE_SYNC_ERROR | 模板/模型同步异常 | TemplateSyncServiceImpl |
| 40001 | SMS_ENGINE_ERROR | 短信引擎调用异常 | SmsEngineServiceImpl、ReplyProcessServiceImpl、FirstReachExecuteServiceImpl |
| 40002 | LLM_INVOKE_ERROR | LLM 调用异常 | LlmServiceImpl、ConversationSummaryServiceImpl、DecisionLlmCaller、LlmAppGenerateClientImpl |
| 40003 | THIRD_PARTY_API_ERROR | 三方接口调用异常 | RaasServiceImpl（用户中心登录） |
| 40004 | DECODE_GRPC_ERROR | 加解密 GRPC 异常 | DecodeGrpcClient、GrpcClientInitConfig |
| 40005 | ALARM_SEND_ERROR | 告警发送异常 | AlarmApiClient 内部（仅日志，不递归告警） |
| 50001 | ROCKETMQ_CONSUMER_ERROR | RocketMQ 消费异常 | RocketMqConsumerService |

## 新增告警码

1. 在 `AlarmSendCodeEnum` 中新增枚举值，code 落在对应区间（1~5 开头）。
2. 在本文档和 `.cursor/rules/alarm-usage.mdc` 中补充说明与使用场景。

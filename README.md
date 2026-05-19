# sms-agent

AI 短信 Agent 多模块项目：策略配置、任务与案件管理、Agent 编排、客户回复处理、短信引擎对接等。

## 模块说明

| 模块 | 说明 |
|------|------|
| **sms-agent-web** | 与前端交互的接口层：Controller / Service / VO / DTO；登录、策略、任务、会话、Agent 编排、默认配置、商户等。 |
| **sms-agent-task** | 作业与消息消费：定时任务（首次触达、模板同步等）、RocketMQ 消费（客户回复）、短信引擎 HTTP 调用。 |
| **sms-agent-common** | 公共实体、Mapper、工具类、枚举、LLM 调用、统一返回格式（ApiResult/Result）。**编排静默**（`slient_start_time` / `slient_end_time`）的区间判定与 MQ 延时秒数由 **`AgentSilentWindowHelper`** 统一实现，客户回复与首次触达作业共用。 |

技术栈与版本见 [.cursor/docs/tech-stack.md](.cursor/docs/tech-stack.md)。

## 本地运行

### 环境要求

- JDK 17
- Maven 3.6+
- OceanBase（或兼容 MySQL 的库）、Redis、RocketMQ、Etcd（RocketMQ 使用）

### 启动方式

1. **编译**
   ```bash
   mvn clean install -DskipTests
   ```

2. **启动 Web 服务**（端口以实际配置为准，默认如 8080）
   ```bash
   cd sms-agent-web && mvn spring-boot:run
   ```

3. **启动 Task 服务**（独立进程，消费 MQ、执行定时任务）
   ```bash
   cd sms-agent-task && mvn spring-boot:run
   ```

### 关键配置

- **数据库**：OceanBase（MySQL 兼容），连接与驱动见 [.cursor/docs/tech-stack.md](.cursor/docs/tech-stack.md)。
- **短信引擎**：`sms-engine.send-url`、`sms-engine.template-list-url`、`sms-engine.merchantId` / `merchantKey` / `systemName`。
- **RocketMQ**：由 `br-rocketmq-starter` 与 Etcd 管理，见各模块 `application*.yml`。
- **日志**：项目默认日志级别为 warn；异常使用 `log.error`，业务/校验使用 `log.warn`，禁止 `log.info`。

## 接口约定

- **前端接口**（sms-agent-web）：统一返回 `ApiResult<T>`，`code` 仅使用 `"1"`（成功）、`"0"`（失败）、`"100003"`（参数错误）、`"500"`（系统异常）。详见 [.cursor/rules/api-response-format.mdc](.cursor/rules/api-response-format.mdc)。
- **短信引擎回调**（`sms-agent-web`）：发送状态回调正常处理时 HTTP 200、Body 纯文本 `success`/`failure`（见 [.cursor/docs/sendstatus/短信发送状态回调接口文档.md](.cursor/docs/sendstatus/短信发送状态回调接口文档.md)）；用户回复回调为纯文本 `success`/`failure`（见 [.cursor/docs/reply/客户回复接口文档.md](.cursor/docs/reply/客户回复接口文档.md)）。校验失败等路径可能返回 JSON，以各对接文档为准。与控制台 `ApiResult` 不同。

## 测试

```bash
 mvn test
```

## 仓库

- Git 远程：`http://git.100credit.cn/pd_str/sms-agent.git`
- 推送示例：`git remote add origin <url> && git branch -M main && git push -uf origin main`

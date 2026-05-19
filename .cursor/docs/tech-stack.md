# 技术栈与版本

本文档描述 sms-agent 项目的主要技术栈版本与关键配置，与 [.cursor/rules/global.mdc](../rules/global.mdc) 中的约定一致。

## 运行时与框架

| 组件 | 版本 | 说明 |
|------|------|------|
| JDK | 17 | 编译与运行 |
| Spring Boot | 3.5.6 | 父 POM 统一管理 |
| Maven | 3.6+ | 构建 |

## 数据库与 ORM

| 组件 | 版本 | 说明 |
|------|------|------|
| OceanBase（MySQL 协议） | MySQL Connector/J（`mysql-connector-j`，父 POM `mysql.version` 与 Spring Boot 3.5.6 BOM 一致） | 主库，JDBC 使用 `jdbc:mysql://`；父 POM 对 `mysql-connector-j` 排除其传递的 `protobuf-java` 4.x，并锁定 `protobuf-java` 与 gRPC 一致，避免与 `grpc-encode-mapping-rely` 冲突 |
| MyBatis-Plus | 3.5.9 | ORM；逻辑删除字段 `is_delete`（0-正常，1-删除） |

- 连接与驱动配置见各模块 `application*.yml` 中的 `spring.datasource`。
- BaseEntity 使用 `@TableLogic` 处理逻辑删除；需查已删除记录时使用自定义 Mapper XML。

## 中间件

| 组件 | 版本/说明 |
|------|-----------|
| Redis | 使用 `spring-br-redis-client-jdk17`（2.7.18）、`br-redis-client`（1.0.8） |
| RocketMQ | 客户端 5.3.1；封装 `br-rocketmq-starter` 1.0.5；依赖 Etcd（jetcd-core 0.7.7） |
| Etcd | 0.7.7（jetcd-core），为 br-rocketmq-starter 所需 |

## 其他依赖（选列）

| 组件 | 版本 |
|------|------|
| Logback | 1.5.25 |
| Tomcat Embed | 10.1.47 |
| SpringDoc OpenAPI | 2.8.6 |
| Apache POI | 5.2.5 |
| ElasticJob Lite | 3.0.4 |
| Curator | 5.1.0 |
| gRPC | 1.76.0 |
| Fastjson | 1.2.58 |

## 配置要点

- **短信引擎**（sms-agent-task）  
  - `sms-engine.send-url`：发送接口  
  - `sms-engine.template-list-url`：模板列表接口  
  - `sms-engine.merchantId` / `sms-engine.systemName` / `sms-engine.merchantKey`：鉴权（MD5 使用 UTF-8 编码）

- **日志**  
  - 项目日志级别为 warn；`log.warn()` 用于业务/校验信息，`log.error()` 用于异常，禁止 `log.info()`。

- **接口返回**  
  - 与前端交互：`ApiResult<T>`，code 仅用 `"1"` / `"0"` / `"100003"` / `"500"`。  
  - 与短信引擎回调：发送状态、用户回复在 `sms-agent-web` 正常成功路径多为 **HTTP 200 + 纯文本** `success`/`failure`；细则见 [.cursor/docs/sendstatus/短信发送状态回调接口文档.md](sendstatus/短信发送状态回调接口文档.md)、[.cursor/docs/reply/客户回复接口文档.md](reply/客户回复接口文档.md)。

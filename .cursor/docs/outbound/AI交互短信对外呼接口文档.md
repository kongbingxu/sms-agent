# AI短信对外呼接口文档

## 通用说明

- **预发环境基址**：`http://k8s.brapp.com/compass-api/api/sms-agent-web` 。  
- **生产环境外网基址**：`https://sms-agent.100credit.com` 。  

**外层返参（所有接口相同）**  

| 字段      | 类型                    | 说明                          |
| ------- | --------------------- | --------------------------- |
| code    | String                | 业务状态码，`"1"` 成功；失败见下文或具体接口约定 |
| message | String                | 提示文案                        |
| data    | Object / Array / null | 成功时为各接口业务体；失败时多为 `null`     |

- **失败响应（统一样例）**：  

```json
{  
  "code": "0",  
  "message": "操作失败",  
  "data": null  
}  
```

| 字段      | 类型     | 说明                                   |
| ------- | ------ | ------------------------------------ |
| code    | String | 非 `"1"` 表示失败；参数错误等场景可能为 `"100003"` 等 |
| message | String | 失败原因描述                               |
| data    | null   | 通常无业务体                               |

### 术语：两个「requestId」不要混用

| 场景 | 含义 | 谁生成 |
|------|------|--------|
| 本文档 **§4 案件导入** `caseList[].requestId` | 外呼侧的**请求流水号**（业务自定义，用于外呼与案件关联） | **外呼系统**填写 |
| 短信发送 / 短信引擎回调里的 requestId | **本系统调用短信引擎发短信时生成**的 ID，用于回执、用户回复与发送消息关联 | **sms-agent** 生成 |

用户回复回调（引擎 → sms-agent）里引擎必须回传的是**第二种**，与 §4 导入时的外呼 requestId **不是同一字段语义**。对接时按各接口文档分别处理。

---  

## 1. 查询策略

| 项      | 值                                                                                      |
| ------ | -------------------------------------------------------------------------------------- |
| 方法     | `GET`                                                                                  |
| 路径     | `/api/outbound/v1/strategies`|
| 完整 URL（预发） | `http://k8s.brapp.com/compass-api/api/sms-agent-web/api/outbound/v1/strategies` |
| 完整 URL（生产） | `https://sms-agent.100credit.com/api/outbound/v1/strategies` |
| Query  | `apiCode`（必填）                                                                              |

**返参说明（成功时 `data` 为数组，元素字段）**  

| 字段           | 类型     | 说明   |
| ------------ | ------ | ---- |
| id           | String | 策略id |
| strategyName | String | 策略名称 |
| userType     | String | 业务场景 |

**响应示例（成功，`data` 为集合，多条）**  

```json
{  
  "code": "1",  
  "message": "操作成功",  
  "data": [  
    {  
      "id": "1001",  
      "strategyName": "M1-测试策略",  
      "userType": "M1"  
    },  
    {  
      "id": "1002",  
      "strategyName": "M2-低频策略",  
      "userType": "M2"  
    },  
    {  
      "id": "1003",  
      "strategyName": "通用-提醒",  
      "userType": "REMIND"  
    }  
  ]  
}  
```


---  

## 2. 创建任务

| 字段               | 类型     | 必填  | 说明                         |
| ---------------- | ------ | --- | -------------------------- |
| apiCode          | String | 是   | 商户 ID（api_code）            |
| strategyId       | String | 是   | 策略 ID                      |
| taskName         | String | 是   | 任务名称                       |
| outboundTaskName | String | 否   | 关联的外呼任务名称                  |
| outboundTaskId   | String | 否   | 关联的外呼任务id                  |
| endTime          | String | 是   | 截止时间，`yyyy-MM-dd HH:mm:ss` |

**落库说明**：本接口创建的任务在 `sms_task.source` 固定为 **2（outbound-api）**；控制台「交互短信任务」创建的任务为 **1（sms-agent）**。详见 [数据库设计](../数据库设计.md) 中 `sms_task` 表。

| 项          | 值                                                                     |
| ---------- | --------------------------------------------------------------------- |
| 方法         | `POST`                                                                |
| 路径         | `/api/outbound/v1/tasks`                                                   |
| 完整 URL（预发） | `http://k8s.brapp.com/compass-api/api/sms-agent-web/api/outbound/v1/tasks` |
| 完整 URL（生产） | `https://sms-agent.100credit.com/api/outbound/v1/tasks` |
| Body       | `application/json`                                                    |

**请求示例**  

```json
{  
  "apiCode": "3700001",  
  "strategyId": "1001",  
  "taskName": "三月触达批次A",  
  "endTime": "2025-03-31 18:00:00"  
}  
```

| 字段       | 类型     | 说明                  |
| -------- | ------ | ------------------- |
| id       | String | 任务主键，下游后续案件导入使用该 ID |
| apiCode  | String | 商户 ID（api_code）     |
| taskName | String | 任务名称                |

**响应示例（成功）**：下游主要使用 **`id`**。  

```json
{  
  "code": "1",  
  "message": "操作成功",  
  "data": {  
    "id": "50001",  
    "apiCode": "3700001",  
    "taskName": "三月触达批次A"  
  }  
}  
```


---  

## 3. 查询任务状态
| 项      | 值                                                                                      |
| ------ | -------------------------------------------------------------------------------------- |
| 方法     | `GET`                                                                                  |
| 路径     | `/api/outbound/v1/tasks/status`                                                |
| 完整 URL（预发） | `http://k8s.brapp.com/compass-api/api/sms-agent-web/api/outbound/v1/tasks/status?taskId=50001&apiCode=3700001` |
| 完整 URL（生产） | `https://sms-agent.100credit.com/api/outbound/v1/tasks/status?taskId=50001&apiCode=3700001` |
| Query  | `taskId`（必填，任务主键，与创建任务返回的 `id` 一致）；`apiCode`（非必填，商户 api_code）                                                              |

**返参说明（成功时 `data` 为对象，字段）**  

| 字段         | 类型            | 说明                                                                 |
| ---------- | ------------- | ------------------------------------------------------------------ |
| taskId     | String        | 请求中的任务 ID                                                         |
| taskStatus | Integer / null | `1` 未启动，`2` 运行中，`3` 已完成，`4` 执行失败，`5` 已总结摘要；任务不存在时为 `null` |
| available  | Boolean       | 是否可用：`taskStatus` 为 `1` 或 `2` 时为 `true`，否则为 `false`                  |
| message    | String        | 简要说明，如「未启动」「运行中」「任务已结束」「任务不存在」                                    |

**响应示例（成功，可用）**  

```json
{
  "code": "1",
  "message": "操作成功",
  "data": {
    "taskId": "50001",
    "taskStatus": 2,
    "available": true,
    "message": "运行中"
  }
}
```

**响应示例（成功，不可用：已结束）**  

```json
{
  "code": "1",
  "message": "操作成功",
  "data": {
    "taskId": "50001",
    "taskStatus": 3,
    "available": false,
    "message": "任务已结束"
  }
}
```

**响应示例（成功，不可用：不存在）**  

```json
{
  "code": "1",
  "message": "操作成功",
  "data": {
    "taskId": "99999999",
    "taskStatus": null,
    "available": false,
    "message": "任务不存在"
  }
}
```


---  

## 4. 案件数据导入

**幂等（`requestId`）**：库表 `sms_case` 对 `(task_id, request_id)` 建有唯一索引 `uk_sms_case_task_request`（见仓库 DDL 脚本）；本接口批量写入使用 **`INSERT IGNORE`**。同一 `taskId` 下，**本批重复**或与**库内已有**相同 `requestId` 的行会被静默跳过，**不抛错、不改变外层 `code`/`message` 成功语义**；`total_cases` 按库内实际案件数刷新。服务端打 `warn` 日志（含 JDBC 返回的影响行数等），便于对账。

| 字段       | 类型     | 必填  | 说明            |
| -------- | ------ | --- | ------------- |
| taskId   | String | 是   | 本系统任务 ID      |
| caseList | Array  | 是   | 案件集合，长度 1～500 |

`caseList` 每项：  

| 字段          | 类型     | 必填  | 说明            |
| ----------- | ------ | --- | ------------- |
| caseNo      | String | 否   | 案件编号          |
| requestId   | String | 是   | **外呼侧请求流水号**（见上文「术语」；非短信引擎的 send requestId） |
| orgPhone    | String | 是   | 客户原文手机号       |
| callSummary | String | 否   | 外呼系统通话小计      |
| phone       | String | 是   | log加密手机号      |
| telOpt      | String | 是   | 运营商           |
| province    | String | 是   | 省份            |
| regLocation | String | 是   | 归属地           |
| variables   | String | 否   | 案件变量 JSON 字符串 |

| 项                 | 值                                                                                  |
| ----------------- | ---------------------------------------------------------------------------------- |
| 方法                | `POST`                                                                             |
| 路径                | `/api/outbound/v1/cases`（`taskId` 在 JSON 请求体中）                                                   |
| 完整 URL（预发）        | `http://k8s.brapp.com/compass-api/api/sms-agent-web/api/outbound/v1/cases` |
| 完整 URL（生产）        | `https://sms-agent.100credit.com/api/outbound/v1/cases` |
| Body              | `application/json`                                                                 |

**请求示例（集合多条）**  

```json
{  
  "taskId": "50001",  
  "caseList": [  
    {  
      "caseNo": "CASE-001",
      "requestId": "REQ-001",
      "orgPhone": "13800138000",  
      "callSummary": "客户确认本人，表示下周发工资可还 2000 元，已登记 PTP。",  
      "phone": "13800138000",  
      "telOpt": "移动",  
      "province": "广东省",  
      "regLocation": "深圳",  
      "variables": "{\"amount\":\"1000\",\"dueDate\":\"20250401\"}"  
    }  
  ]  
}  
```

**响应示例（成功）**  

（含部分行因 `requestId` 幂等被跳过时，响应体仍如下，不返回逐条失败原因。）

```json
{  
  "code": "1",  
  "message": "操作成功",  
  "data": null  
}  
```

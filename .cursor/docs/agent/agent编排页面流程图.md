---
config:
  layout: dagre
---
flowchart LR
 subgraph Frontend["前端请求"]
    direction TB
        QueryOB1["查询OB: sms_agent_config表<br>根据agent_config_id"]
        LoadConfig["加载Agent编排配置"]
        QueryOB2["查询OB: sms_template_tag_binding表<br>根据agent_config_id<br>获取模板绑定关系（tag_name）"]
        ReturnConfig["返回配置+模板绑定"]
        QueryTemplates["查询模板列表<br>sms_template按api_code"]
        CallDownstream1@{ label: "<span style=\"background-color:\">返回模板列表</span>" }
        ManualBind{"绑定方式"}
        BindTags["绑定标签"]
        CallAI1["调用AI模型接口<br>传入打标提示词+模板列表<br>llm_type=TAGGING"]
        WriteLLMLog1["写入OB: sms_llm_log表<br>记录调用日志"]
        ParseAI["解析AI返回的标签JSON"]
        ReturnBindResult["返回打标结果给前端<br>不写binding表"]
        GetSelectedTemplates["获取已选模板<br>前端传入bindings"]
        GenerateRule["生成业务规则"]
        CallAI2["调用AI模型接口<br>传入规则生成提示词+模板信息<br>llm_type=RULE_GEN"]
        WriteLLMLog2["写入OB: sms_llm_log表<br>记录调用日志"]
        ParseRule["解析生成的业务规则"]
        ReturnRule["返回业务规则给前端<br>不写业务表"]
        ValidateConfig["校验配置完整性"]
        SaveOrchestration["保存Agent编排配置"]
        UpdateOB2["更新OB: sms_agent_config表<br>model_route/提示词等"]
        UpdateOB3["物理删除旧binding后<br>全量插入sms_template_tag_binding<br>存tag_name；回写sms_strategy"]
        ReturnSaveResult["返回保存结果"]
        BuildPrompt["构建完整提示词<br>business_rule_prompt+模板Schema<br>+mock_variable"]
        TestSandbox["调试沙箱"]
        CallAI3["调用AI模型接口<br>测试决策<br>llm_type=DECISION"]
        WriteLLMLog3["写入OB: sms_llm_log表<br>记录调用日志"]
        ReturnTestResult["返回测试结果<br>包含llm_thought"]
  end
    LoadConfig --> QueryOB1
    QueryOB1 --> QueryOB2
    QueryOB2 --> ReturnConfig
    QueryTemplates --> CallDownstream1
    BindTags --> ManualBind
    ManualBind -- 手动绑定 --> ReturnBindResult
    ManualBind -- AI打标 --> CallAI1
    CallAI1 --> WriteLLMLog1
    WriteLLMLog1 --> ParseAI
    ParseAI --> ReturnBindResult
    GenerateRule --> GetSelectedTemplates
    GetSelectedTemplates --> CallAI2
    CallAI2 --> WriteLLMLog2
    WriteLLMLog2 --> ParseRule
    ParseRule --> ReturnRule
    SaveOrchestration --> ValidateConfig
    ValidateConfig --> UpdateOB2
    UpdateOB2 --> UpdateOB3
    UpdateOB3 --> ReturnSaveResult
    TestSandbox --> BuildPrompt
    BuildPrompt --> CallAI3
    CallAI3 --> WriteLLMLog3
    WriteLLMLog3 --> ReturnTestResult
    Frontend -. agent_config_id .-> StrategyFlow["策略配置流程"] & TaskFlow["短信任务流程"]

    CallDownstream1@{ shape: rect}
    style QueryOB1 fill:#e8f5e9
    style QueryOB2 fill:#e8f5e9
    style QueryTemplates fill:#fff4e1
    style CallDownstream1 fill:#ffe1f5
    style CallAI1 fill:#e1f5ff
    style WriteLLMLog1 fill:#f3e5f5
    style CallAI2 fill:#e1f5ff
    style WriteLLMLog2 fill:#f3e5f5
    style ReturnRule fill:#e8f5e9
    style UpdateOB2 fill:#fff4e1
    style UpdateOB3 fill:#fff4e1
    style CallAI3 fill:#e1f5ff
    style WriteLLMLog3 fill:#f3e5f5

package com.br.sms.agenttask.service;

/**
 * 模板同步服务：从短信引擎拉取各商户模板列表，按商户先物理删除本库再批量插入 sms_template；
 * 调用一次 LLM llmMerchants（不传 apiCode）获取模型列表，按各商户物理删除后批量写入 sms_llm_model。
 */
public interface TemplateSyncService {

    /**
     * 执行全量同步：查有效商户 → 逐商户拉取模板、物理删除、批量插入；再调用一次 llmMerchants 获取模型列表，按各商户物理删除、批量插入 sms_llm_model。
     */
    void syncAll();

    /**
     * 按商户同步模板：拉取引擎模板列表，物理删除本库该商户模板后批量插入（需通过代理调用以保证事务生效）。
     */
    void syncByApiCode(String apiCode);

    /**
     * 同步 LLM 模型列表一次：全量删除 sms_llm_model 后按各商户批量写入（需通过代理调用以保证事务生效）。
     */
    void syncLlmModelsOnce();
}

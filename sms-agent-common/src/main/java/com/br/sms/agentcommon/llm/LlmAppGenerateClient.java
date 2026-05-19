package com.br.sms.agentcommon.llm;

import java.util.List;

/**
 * LLM 应用接口客户端：内容生成（generate）、获取商户可用模型（llmMerchants）
 * 四个场景（打标、生成规则、决策、对话总结）统一调用 generate，通过 messages 区分。
 * web（打标/生成规则/沙箱）与 task（客户回复）共用。
 *
 * @author Generated
 */
public interface LlmAppGenerateClient {

    /**
     * 调用 POST /v1/llm/App/generate
     * 入参不传 variableMap；system.content 变量须在调用前替换
     *
     * @param request 入参
     * @return 返参，配置未就绪或调用失败时可返回 null
     */
    LlmGenerateResponse generate(LlmGenerateRequest request);

    /**
     * 调用 POST /v1/llm/App/llmMerchants
     *
     * @param request 入参（apiCode）
     * @return 返参，失败时可返回 null
     */
    LlmMerchantsResponse listMerchants(LlmMerchantsRequest request);
}

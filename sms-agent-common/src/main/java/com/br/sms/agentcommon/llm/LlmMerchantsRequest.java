package com.br.sms.agentcommon.llm;

import lombok.Data;

/**
 * 获取商户可用模型接口（/v1/llm/App/llmMerchants）入参
 *
 * @author Generated
 */
@Data
public class LlmMerchantsRequest {

    /**
     * 唯一标识，如 apiCode
     */
    private String apiCode;
}

package com.br.sms.agentcommon.llm;

import lombok.Data;

import java.util.List;

/**
 * 获取商户可用模型接口（/voice/llmApp/llmMerchants）返参
 * 成功时 code 为字符串 "000000"。
 *
 * @author Generated
 */
@Data
public class LlmMerchantsResponse {

    /** 成功为 "000000" */
    private String code;
    private String message;
    private List<LlmMerchantItem> data;

    @Data
    public static class LlmMerchantItem {
        private Long llmMerchantId;
        private String llmMerchantName;
    }
}

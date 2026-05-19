package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * LLM 模型表（全平台共用，与 llmMerchants 接口对应；同步任务全量覆盖，不按商户区分）
 *
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_llm_model")
public class SmsLlmModel extends BaseEntity {

    /**
     * 路由 id（对应 generate 请求的 llmMerchantId）
     */
    private String llmMerchantId;

    /**
     * 路由名称（模型展示名）
     */
    private String llmMerchantName;

    /**
     * 扩展字段
     */
    private String extend;
}

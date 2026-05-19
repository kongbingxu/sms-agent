package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 商户配置表
 * 
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_api_code_config")
public class SmsApiCodeConfig extends BaseEntity {

    /**
     * 商户ID（apicode）
     */
    private String apiCode;

    /**
     * 公司ID（用于短信引擎 compId）
     */
    private String cid;

    /**
     * 商户名称
     */
    private String merchantName;
}

package com.br.sms.agenttask.provider.dto;

import lombok.Data;

import java.util.Map;

/**
 * 短信发送请求
 * 
 * @author Generated
 */
@Data
public class SmsSendRequest {

    /**
     * 请求ID（用于回调，雪花算法生成）
     */
    private String requestId;

    /**
     * 商户ID
     */
    private String apiCode;

    /**
     * 公司ID（短信引擎 compId，来自 sms_api_code_config.cid）
     */
    private Integer compId;

    /**
     * 目标手机号（明文）
     */
    private String phone;

    /**
     * 短信模板名称（templateKey，来自引擎 2.1）
     */
    private String templateKey;

    /**
     * 模板ID（来自下游短信引擎）
     */
    private Long templateId;

    /**
     * 短信内容（已替换变量）
     */
    private String content;

    /**
     * 省份（condition.areaProvince）
     */
    private String areaProvince;

    /**
     * 城市（condition.areaCity）
     */
    private String areaCity;

    /**
     * 运营商（condition.telOperatorType，0/1/2/3）
     */
    private Integer telOperatorType;

    /**
     * 模板变量（可选，用于记录）
     */
    private Map<String, Object> variables;
}

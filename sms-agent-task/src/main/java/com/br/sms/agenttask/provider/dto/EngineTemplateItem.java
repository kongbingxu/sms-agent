package com.br.sms.agenttask.provider.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Data;

/**
 * 短信引擎 2.1 接口返回的模板项（content 数组元素）
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class EngineTemplateItem {

    /** 模板ID，对应 engineTemplateId */
    private Integer id;
    /** 模板名称，对应 keyName */
    private String keyName;
    /** 模板内容，可能含 ${var} 占位符 */
    private String body;
    /** 系统/商户侧模板标识，接口返回时可能携带 */
    private String systemId;
}

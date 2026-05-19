package com.br.sms.agenttask.provider.dto;

import lombok.Data;

/**
 * 短信发送响应
 * 
 * @author Generated
 */
@Data
public class SmsSendResponse {

    /**
     * 是否成功
     */
    private Boolean success;

    /**
     * 外部系统返回的消息ID
     */
    private String externalMessageId;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 短信引擎接口返回的 result 完整内容（JSON），供落库 sms_message.send_result
     */
    private String sendResult;
}

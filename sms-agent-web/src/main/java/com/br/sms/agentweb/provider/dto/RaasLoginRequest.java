package com.br.sms.agentweb.provider.dto;

import lombok.Data;

/**
 * 用户中心登录请求参数
 *
 * @author Generated
 */
@Data
public class RaasLoginRequest {

    private String username;
    private String password;
    private String captcha;
    private String sessionId;
    /**
     * 系统类型
     */
    private String systemType;
}

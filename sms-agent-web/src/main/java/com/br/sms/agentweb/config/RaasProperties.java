package com.br.sms.agentweb.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 用户中心（RAAS）配置
 *
 * @author Generated
 */
@Data
@Component
@ConfigurationProperties(prefix = "raas")
public class RaasProperties {

    /**
     * 用户中心 BaseURL
     */
    private String baseUrl;
    /**
     * 登录接口 URL
     */
    private String loginUrl;
    /**
     * 登出接口 URL（用户中心 auth/loginOut 等，与部署环境约定）
     */
    private String logoutUrl;
    /**
     * 是否走代理
     */
    private Boolean isProxy = false;
}

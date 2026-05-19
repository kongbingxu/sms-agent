package com.br.sms.agentweb.provider.dto;

import lombok.Data;

/**
 * 用户中心登出调用结果
 *
 * @author Generated
 */
@Data
public class RaasLogoutResult {

    /**
     * 是否调用成功且用户中心返回成功
     */
    private boolean success;
    /**
     * 失败时的错误信息
     */
    private String message;
}

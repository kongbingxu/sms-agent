package com.br.sms.agentweb.provider.dto;

import lombok.Data;

/**
 * 用户中心登录调用结果（供 AuthService 分支判断）
 *
 * @author Generated
 */
@Data
public class RaasLoginResult {

    /**
     * 是否调用成功且用户中心返回成功
     */
    private boolean success;
    /**
     * 失败时的错误信息（如账号密码错误、验证码错误）
     */
    private String message;
    /**
     * 成功时用户中心返回的用户角色权限信息（JSON 或对象，与用户中心约定）
     */
    private String userRolePermissionJson;
}

package com.br.sms.agentweb.provider;

import com.br.sms.agentweb.provider.dto.RaasLoginRequest;
import com.br.sms.agentweb.provider.dto.RaasLoginResult;
import com.br.sms.agentweb.provider.dto.RaasLogoutRequest;
import com.br.sms.agentweb.provider.dto.RaasLogoutResult;

/**
 * 用户中心（RAAS）认证服务：登录
 *
 * @author Generated
 */
public interface RaasService {

    /**
     * 调用用户中心登录接口
     *
     * @param request 登录参数（用户名、密码、验证码、sessionId）
     * @return 成功时含用户角色权限信息，失败时含错误原因
     */
    RaasLoginResult login(RaasLoginRequest request);

    /**
     * 调用用户中心登出接口
     *
     * @param request 登出参数（sessionId 等，与用户中心表单字段一致）
     * @return 成功或失败及原因
     */
    RaasLogoutResult logout(RaasLogoutRequest request);
}

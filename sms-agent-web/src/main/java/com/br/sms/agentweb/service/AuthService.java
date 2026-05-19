package com.br.sms.agentweb.service;

import com.br.sms.agentweb.dto.LoginDTO;
import com.br.sms.agentweb.dto.LogoutDTO;
import com.br.sms.agentcommon.dto.SmsAgentUserDetail;

/**
 * 登录模块服务：登录、登出
 *
 * @author Generated
 */
public interface AuthService {

    /**
     * 登录：校验参数、调用用户中心、成功则写 Redis 并返回用户角色信息
     *
     * @param loginDTO 用户名、密码、验证码、sessionId
     * @return 用户角色信息
     */
    SmsAgentUserDetail login(LoginDTO loginDTO);

    /**
     * 登出：按 sessionId 清除 Redis 会话，再调用用户中心登出
     *
     * @param logoutDTO sessionId（及可选 systemType）
     */
    void logout(LogoutDTO logoutDTO);
}

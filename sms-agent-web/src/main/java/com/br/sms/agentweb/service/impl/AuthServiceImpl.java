package com.br.sms.agentweb.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.br.sms.agentcommon.dto.SmsAgentUserDetail;
import com.br.sms.agentcommon.dto.SmsAgentUserInfo;
import com.br.sms.agentweb.dto.LoginDTO;
import com.br.sms.agentweb.dto.LoginResponse;
import com.br.sms.agentweb.dto.LogoutDTO;
import com.br.sms.agentweb.dto.UserApicodeVO;
import com.br.sms.agentweb.exception.BusinessException;
import com.br.sms.agentweb.provider.RaasService;
import com.br.sms.agentweb.provider.dto.RaasLoginRequest;
import com.br.sms.agentweb.provider.dto.RaasLoginResult;
import com.br.sms.agentweb.provider.dto.RaasLogoutRequest;
import com.br.sms.agentweb.provider.dto.RaasLogoutResult;
import com.br.sms.agentweb.service.AuthService;
import com.br.sms.agentweb.service.UserApicodeService;
import com.br.sms.agentweb.util.RedisAuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;

/**
 * 登录模块服务实现
 *
 * @author Generated
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final String AUTH_SESSION_TYPE = "AUTH_SESSION";
    private static final int REDIS_TTL_SECONDS = 1800;

    private final RaasService raasService;
    private final RedisAuthService redisAuthService;
    private final UserApicodeService userApicodeService;

    @Override
    public SmsAgentUserDetail login(LoginDTO loginDTO) {
        RaasLoginRequest request = new RaasLoginRequest();
        request.setUsername(loginDTO.getUsername());
        request.setPassword(loginDTO.getPassword());
        request.setCaptcha(loginDTO.getCaptcha());
        request.setSessionId(loginDTO.getSessionId());
        request.setSystemType(loginDTO.getSystemType());
        RaasLoginResult result = raasService.login(request);
        if (!result.isSuccess()) {
            String msg = result.getMessage() != null ? result.getMessage() : "登录失败";
            if ("用户中心调用失败，请稍后重试".equals(msg) || "系统异常".equals(msg) || "用户中心未配置".equals(msg)) {
                throw new RuntimeException(msg);
            }
            throw new BusinessException(msg);
        }
        String json = result.getUserRolePermissionJson();
        if (json == null || json.isBlank()) {
            log.warn("用户中心登录成功但未返回用户角色权限信息");
            throw new BusinessException("登录失败");
        }
        JSONObject jsonObject = JSON.parseObject(json);
        SmsAgentUserInfo user = JSON.parseObject(jsonObject.getString("data"), SmsAgentUserInfo.class);
        if (user != null && user.getId() != null) {
            UserApicodeVO userApicode = userApicodeService.getByUserId(user.getId().longValue());
            if (userApicode != null) {
                user.setApiCode(userApicode.getApiCode());
            }
        }
        LoginResponse loginResponse = JSONObject.parseObject(jsonObject.getString("data"), LoginResponse.class);
        SmsAgentUserDetail userDetail = new SmsAgentUserDetail(user, loginResponse.getRoleList(), loginResponse.getResourcesList(), new HashMap<>(16));
        userDetail.setSessionId(loginDTO.getSessionId());
        userDetail.setPassword(null);
        redisAuthService.set(loginDTO.getSessionId(), JSON.toJSONString(userDetail), REDIS_TTL_SECONDS, AUTH_SESSION_TYPE);
        return userDetail;
    }

    @Override
    public void logout(LogoutDTO logoutDTO) {
        redisAuthService.del(logoutDTO.getSessionId(), AUTH_SESSION_TYPE);
        RaasLogoutRequest request = new RaasLogoutRequest();
        request.setSessionId(logoutDTO.getSessionId());
        RaasLogoutResult result = raasService.logout(request);
        if (!result.isSuccess()) {
            log.warn("用户中心登出返回失败，本地会话已清除: {}", result.getMessage() != null ? result.getMessage() : "登出失败");
        }
    }
}

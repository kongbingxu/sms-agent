package com.br.sms.agentweb.provider.impl;

import com.br.sms.agentweb.config.RaasProperties;
import com.br.sms.agentweb.provider.RaasService;
import com.br.sms.agentweb.provider.dto.RaasLoginRequest;
import com.br.sms.agentweb.provider.dto.RaasLoginResult;
import com.br.sms.agentweb.provider.dto.RaasLogoutRequest;
import com.br.sms.agentweb.provider.dto.RaasLogoutResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * 用户中心（RAAS）认证服务实现：封装 auth/login、auth/loginOut 调用
 *
 * @author Generated
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RaasServiceImpl implements RaasService {

    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int READ_TIMEOUT_MS = 10000;

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final RaasProperties raasProperties;
    private final RestTemplate restTemplate;
    private final AlarmApiClient alarmClient;

    @Override
    public RaasLoginResult login(RaasLoginRequest request) {
        RaasLoginResult result = new RaasLoginResult();
        result.setSuccess(false);
        String loginUrl = raasProperties.getLoginUrl();
        if (loginUrl == null || loginUrl.isBlank()) {
            log.warn("raas.loginUrl 未配置");
            result.setMessage("用户中心未配置");
            return result;
        }
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("username", request.getUsername());
            form.add("password", request.getPassword());
            form.add("captcha", request.getCaptcha());
            form.add("sessionid", request.getSessionId());
            form.add("systemType", request.getSystemType());
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            HttpEntity<MultiValueMap<String, String>> entity = new HttpEntity<>(form, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(loginUrl, entity, String.class);
            if (!response.getStatusCode().is2xxSuccessful()) {
                result.setMessage("登录失败");
                return result;
            }
            String resp = response.getBody();
            if (resp == null || resp.isBlank()) {
                result.setMessage("登录失败");
                return result;
            }
            if (isUserCenterFailureBody(resp)) {
                result.setMessage(extractMessageFromBody(resp));
                return result;
            }
            result.setSuccess(true);
            result.setUserRolePermissionJson(resp);
        } catch (Exception e) {
            String errorMsg = "用户中心登录调用异常: " + e.getMessage();
            alarmClient.sendAlarm(errorMsg, "用户中心登录异常", AlarmSendCodeEnum.THIRD_PARTY_API_ERROR.getCode());
            result.setMessage("用户中心调用失败，请稍后重试");
        }
        return result;
    }

    @Override
    public RaasLogoutResult logout(RaasLogoutRequest request) {
        RaasLogoutResult result = new RaasLogoutResult();
        result.setSuccess(false);
        if (request.getSessionId() == null || request.getSessionId().isBlank()) {
            result.setMessage("sessionId不能为空");
            return result;
        }
        String logoutUrl = raasProperties.getLogoutUrl();
        if (logoutUrl == null || logoutUrl.isBlank()) {
            log.warn("raas.logoutUrl 未配置");
            result.setMessage("用户中心登出未配置");
            return result;
        }
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("sessionid", request.getSessionId());
            HttpEntity<Void> entity = new HttpEntity<>(headers);
            ResponseEntity<String> response = restTemplate.exchange(logoutUrl, HttpMethod.GET, entity, String.class);
            if (!response.getStatusCode().is2xxSuccessful()) {
                result.setMessage("登出失败");
                return result;
            }
            String resp = response.getBody();
            if (resp == null || resp.isBlank()) {
                result.setMessage("登出失败");
                return result;
            }
            if (isUserCenterFailureBody(resp)) {
                result.setMessage(extractMessageFromBody(resp));
                return result;
            }
            result.setSuccess(true);
        } catch (Exception e) {
            String errorMsg = "用户中心登出调用异常: " + e.getMessage();
            alarmClient.sendAlarm(errorMsg, "用户中心登出异常", AlarmSendCodeEnum.THIRD_PARTY_API_ERROR.getCode());
            result.setMessage("用户中心调用失败，请稍后重试");
        }
        return result;
    }

    /**
     * 判断用户中心返回体是否为业务失败（如 code=0）
     */
    private boolean isUserCenterFailureBody(String body) {
        try {
            Map<?, ?> map = OBJECT_MAPPER.readValue(body, Map.class);
            Object code = map.get("code");
            if (code == null) {
                return false;
            }
            return !"000000".equals(String.valueOf(code));
        } catch (Exception e) {
            return false;
        }
    }

    private String extractMessageFromBody(String body) {
        try {
            Map<?, ?> map = OBJECT_MAPPER.readValue(body, Map.class);
            Object msg = map.get("message");
            return msg != null ? msg.toString() : "登录失败";
        } catch (Exception e) {
            return "登录失败";
        }
    }
}

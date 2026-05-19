package com.br.sms.agentweb.aspect;

import com.alibaba.fastjson.JSON;
import com.br.sms.agentcommon.common.ApiResult;
import com.br.sms.agentcommon.common.enums.ServiceResultEnum;
import com.br.sms.agentcommon.context.ThreadContextInfo;
import com.br.sms.agentcommon.dto.SmsAgentUserDetail;
import com.br.sms.agentweb.util.RedisAuthService;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.context.support.WebApplicationContextUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/**
 * Session 校验拦截器：从请求中取 sessionId，从 Redis 取用户信息并放入线程上下文，校验失败时返回统一失败结果
 *
 * @author Generated
 */
@Configuration
public class SessionInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(SessionInterceptor.class);
    private static final String AUTH_SESSION_TYPE = "AUTH_SESSION";
    private static final int SESSION_EXPIRE_SECONDS = 1800;

    @Autowired
    private RedisAuthService redisService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String sessionId = request.getParameter("sessionId");
        if (!StringUtils.hasText(sessionId)) {
            sessionId = request.getHeader("sessionId");
        }
        if (sessionId != null) {
            SmsAgentUserDetail userDetail = getCacheAuthUser(sessionId, request);
            if (userDetail == null) {
                checkFailedResult(response);
                return false;
            }
            ThreadContextInfo.setUser(userDetail);
            return true;
        }
        log.warn("【session校验失败】sessionId 为空");
        checkFailedResult(response);
        return false;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
        ThreadContextInfo.removeUser();
    }

    private void checkFailedResult(HttpServletResponse response) throws IOException {
        response.setHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE);
        try (ServletOutputStream outputStream = response.getOutputStream()) {
            ApiResult<Void> result = ApiResult.fail(ServiceResultEnum.FAIL.getCode(), "session无效或已过期");
            outputStream.write(JSON.toJSONBytes(result));
        }
    }

    private SmsAgentUserDetail getCacheAuthUser(String sessionId, HttpServletRequest request) {
        if (this.redisService == null) {
            BeanFactory factory = WebApplicationContextUtils.getRequiredWebApplicationContext(request.getServletContext());
            this.redisService = (RedisAuthService) factory.getBean("redisAuthService");
        }
        String result = this.redisService.get(sessionId, AUTH_SESSION_TYPE);
        if (!StringUtils.hasText(result)) {
            log.warn("【session校验失败】获取到用户信息为空");
            return null;
        }
        SmsAgentUserDetail userDetail = JSON.parseObject(result, SmsAgentUserDetail.class);
        this.redisService.expire(sessionId, AUTH_SESSION_TYPE, SESSION_EXPIRE_SECONDS);
        return userDetail;
    }
}

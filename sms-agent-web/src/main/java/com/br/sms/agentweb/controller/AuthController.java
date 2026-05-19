package com.br.sms.agentweb.controller;

import com.br.sms.agentcommon.common.ApiResult;
import com.br.sms.agentcommon.dto.SmsAgentUserDetail;
import com.br.sms.agentweb.dto.LoginDTO;
import com.br.sms.agentweb.dto.LogoutDTO;
import com.br.sms.agentweb.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 登录模块：登录、登出
 *
 * @author Generated
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /**
     * 登录
     */
    @PostMapping("/login")
    public ApiResult<SmsAgentUserDetail> login(@Valid @RequestBody LoginDTO loginDTO) {
        SmsAgentUserDetail vo = authService.login(loginDTO);
        return ApiResult.success(vo);
    }

    /**
     * 登出：清除本地会话并调用用户中心登出
     */
    @PostMapping("/logout")
    public ApiResult<Void> logout(@Valid @RequestBody LogoutDTO logoutDTO) {
        authService.logout(logoutDTO);
        return ApiResult.success();
    }
}

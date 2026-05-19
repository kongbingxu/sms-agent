package com.br.sms.agentweb.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 登出入参
 *
 * @author Generated
 */
@Data
public class LogoutDTO {

    @NotBlank(message = "sessionId不能为空")
    private String sessionId;
}

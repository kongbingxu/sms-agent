package com.br.sms.agentweb.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 保存用户 apicode 绑定（单个或多个英文逗号分隔）
 *
 * @author Generated
 */
@Data
public class UserApicodeSaveDTO {

    @NotNull(message = "用户ID不能为空")
    private Long userId;

    private String apiCode;
}

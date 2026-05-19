package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 编辑商户入参（仅可更新商户名称）
 *
 * @author Generated
 */
@Schema(description = "编辑商户入参，仅可更新商户名称")
@Data
public class MerchantUpdateDTO {

    @Schema(description = "商户名称")
    @NotBlank(message = "商户名称不能为空")
    private String merchantName;
}

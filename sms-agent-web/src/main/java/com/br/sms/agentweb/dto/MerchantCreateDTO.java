package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 新建商户入参
 *
 * @author Generated
 */
@Schema(description = "新建商户入参：apiCode、cid、商户名称")
@Data
public class MerchantCreateDTO {

    @Schema(description = "商户ID，api_code，创建后不可修改")
    @NotBlank(message = "API Code不能为空")
    private String apiCode;

    @Schema(description = "公司ID，用于短信引擎 compId")
    @NotBlank(message = "CID不能为空")
    private String cid;

    @Schema(description = "商户名称")
    @NotBlank(message = "商户名称不能为空")
    private String merchantName;
}

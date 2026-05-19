package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 商户视图对象（用于下拉等）
 *
 * @author Generated
 */
@Schema(description = "商户简要信息，用于下拉选择")
@Data
public class MerchantVO {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "商户ID，api_code")
    private String apiCode;

    @Schema(description = "商户名称")
    private String merchantName;
}

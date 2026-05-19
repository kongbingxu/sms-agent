package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 商户列表查询 DTO（分页）
 *
 * @author Generated
 */
@Schema(description = "商户列表分页查询：当前页、每页大小")
@Data
public class MerchantListQueryDTO {

    @Schema(description = "当前页码")
    private Long current = 1L;

    @Schema(description = "每页大小")
    private Long size = 10L;
}

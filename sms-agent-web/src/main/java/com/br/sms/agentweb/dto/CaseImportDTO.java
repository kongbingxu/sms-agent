package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 案件导入DTO
 *
 * @author Generated
 */
@Schema(description = "案件导入入参：任务ID、商户、案件编号、手机号、运营商/省份/归属地、案件变量 JSON")
@Data
public class CaseImportDTO {

    @Schema(description = "任务ID")
    @NotNull(message = "任务ID不能为空")
    private Long taskId;

    @Schema(description = "商户ID api_code")
    @NotBlank(message = "商户ID不能为空")
    private String apiCode;

    @Schema(description = "案件编号")
    private String caseNo;

    @Schema(description = "手机号")
    @NotBlank(message = "手机号不能为空")
    private String phone;

    @Schema(description = "运营商")
    private String telOpt;

    @Schema(description = "省份")
    private String province;

    @Schema(description = "归属地")
    private String regLocation;

    @Schema(description = "案件变量 JSON")
    private String variables;
}

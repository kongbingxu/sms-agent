package com.br.sms.agentweb.dto.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 外呼开放接口：单条案件导入
 */
@Schema(description = "案件导入单行")
@Data
public class OutboundOpenCaseItemDTO {

    @Schema(description = "案件编号")
    private String caseNo;

    @Schema(description = "请求流水号")
    @NotBlank(message = "requestId不能为空")
    private String requestId;

    @Schema(description = "客户原文手机号")
    @NotBlank(message = "orgPhone不能为空")
    private String orgPhone;

    @Schema(description = "外呼通话小计")
    private String callSummary;

    @Schema(description = "log 加密手机号")
    @NotBlank(message = "phone不能为空")
    private String phone;

    @Schema(description = "运营商")
    @NotBlank(message = "telOpt不能为空")
    private String telOpt;

    @Schema(description = "省份")
    @NotBlank(message = "province不能为空")
    private String province;

    @Schema(description = "归属地")
    @NotBlank(message = "regLocation不能为空")
    private String regLocation;

    @Schema(description = "案件变量 JSON 字符串")
    private String variables;
}

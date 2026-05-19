package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 策略创建DTO（策略编号由后端「生成策略编号」接口生成，前端获取后随创建请求上送）
 *
 * @author Generated
 */
@Schema(description = "策略创建入参：策略编号、商户ID、策略名称、用户类型、源策略ID（复制时填）")
@Data
public class StrategyCreateDTO {

    @Schema(description = "策略编号，由前端先调「生成策略编号」接口获取再上送")
    @NotBlank(message = "策略编号不能为空")
    private String strategyCode;

    @Schema(description = "商户ID，api_code")
    @NotBlank(message = "商户ID不能为空")
    private String apiCode;

    @Schema(description = "策略名称")
    @NotBlank(message = "策略名称不能为空")
    private String strategyName;

    @Schema(description = "用户类型，业务场景/策略备注")
    @NotBlank(message = "业务场景不能为空")
    private String userType;

    @Schema(description = "源策略ID，有值表示复制该策略；无值表示空白策略")
    private Long sourceStrategyId;
}

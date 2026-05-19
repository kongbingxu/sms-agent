package com.br.sms.agentweb.dto.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 外呼开放接口：有效策略选项（列表元素）
 */
@Schema(description = "有效策略选项")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class OutboundEffectiveStrategyOptionVO {

    @Schema(description = "策略 id")
    private String id;

    @Schema(description = "策略名称")
    private String strategyName;

    @Schema(description = "业务场景 / 用户类型")
    private String userType;
}

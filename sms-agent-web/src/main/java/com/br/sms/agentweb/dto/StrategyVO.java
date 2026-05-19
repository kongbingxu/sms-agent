package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 策略视图对象
 *
 * @author Generated
 */
@Schema(description = "策略视图：主键、apiCode、编排ID、策略编号/名称、商户名、是否有效等")
@Data
public class StrategyVO {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "商户ID，api_code")
    private String apiCode;

    @Schema(description = "Agent 编排配置ID")
    private Long agentConfigId;

    @Schema(description = "策略编号")
    private String strategyCode;

    @Schema(description = "策略名称")
    private String strategyName;

    @Schema(description = "用户类型，策略备注/业务场景")
    private String userType;

    @Schema(description = "商户名称，关联 sms_api_code_config.merchant_name")
    private String merchantName;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    @Schema(description = "是否有效，0-否 1-是，已保存编排为有效")
    private Integer isEffective;
}

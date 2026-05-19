package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 策略查询DTO
 *
 * @author Generated
 */
@Schema(description = "策略列表查询：商户ID、关键词模糊、分页")
@Data
public class StrategyQueryDTO {

    @Schema(description = "商户ID，全部商户筛选")
    private String apiCode;

    @Schema(description = "关键词，策略 ID/策略名称/策略备注 模糊查询")
    private String keyword;

    @Schema(description = "当前页码")
    private Long current = 1L;

    @Schema(description = "每页大小")
    private Long size = 10L;
}

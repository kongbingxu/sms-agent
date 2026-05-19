package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 默认配置 VO（查询返回）
 */
@Schema(description = "默认配置：id、apiCode、key、value、extend")
@Data
public class DefaultConfigVO {

    @Schema(description = "主键ID")
    private Long id;
    @Schema(description = "商户ID，空表示全局")
    private String apiCode;
    @Schema(description = "配置键，如 SUMMARY、DECISION、TAGGING、RULE_GEN")
    private String key;
    @Schema(description = "配置值，如提示词全文")
    private String value;
    @Schema(description = "扩展字段")
    private String extend;
}

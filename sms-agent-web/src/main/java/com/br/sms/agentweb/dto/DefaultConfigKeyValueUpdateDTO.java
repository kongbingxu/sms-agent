package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 默认配置批量更新单项（仅允许修改已存在 key 的 value）
 */
@Schema(description = "默认配置单项：key、value")
@Data
public class DefaultConfigKeyValueUpdateDTO {

    @Schema(description = "配置键，如 SUMMARY、DECISION、TAGGING、RULE_GEN，必填")
    @NotBlank(message = "key不能为空")
    private String key;

    @Schema(description = "配置值，如提示词全文，必填")
    @NotBlank(message = "value不能为空")
    private String value;
}

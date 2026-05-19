package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 默认配置批量按 key 更新入参
 */
@Schema(description = "默认配置批量更新：仅更新已存在的 key，不允许新增键")
@Data
public class DefaultConfigBatchUpdateDTO {

    @Schema(description = "待更新的键值列表，每项 key 须在表中已存在")
    @NotEmpty(message = "items不能为空")
    @Valid
    private List<DefaultConfigKeyValueUpdateDTO> items;
}

package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 商户配置视图对象（列表、下拉、编辑弹窗）
 *
 * @author Generated
 */
@Schema(description = "商户配置：id、apiCode、cid、商户名称、创建/更新时间")
@Data
public class MerchantConfigVO {

    @Schema(description = "主键ID")
    private Long id;

    @Schema(description = "商户ID，api_code")
    private String apiCode;

    @Schema(description = "公司ID，用于短信引擎 compId")
    private String cid;

    @Schema(description = "商户名称")
    private String merchantName;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}

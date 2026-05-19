package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 模板及绑定信息 VO（加载编排时每条模板的勾选状态与标签）
 * 前后端仅使用 engineTemplateId 标识模板，不暴露模板表主键 id。
 */
@Schema(description = "模板及绑定：引擎模板ID、名称、内容、是否勾选、标签名、标签来源")
@Data
public class TemplateWithBindingVO {

    @Schema(description = "短信引擎模板ID，sms_template.engine_template_id，前后端统一用此标识模板")
    private Long engineTemplateId;

    @Schema(description = "模板名称 key_name")
    private String keyName;

    @Schema(description = "模板内容 body")
    private String body;

    @Schema(description = "是否已勾选，候选回复池")
    private Boolean selected;

    @Schema(description = "标签名称，已绑定时非空，如身份核验-首问")
    private String tagName;

    @Schema(description = "标签来源，1-手动绑定 2-AI打标")
    private Integer tagSource;
}

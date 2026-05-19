package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * AI 打标返回 VO
 */
@Schema(description = "AI 打标结果：摘要、使用的模型、每条模板的打标结果")
@Data
public class AiTagResultVO {

    @Schema(description = "摘要，如「AI 打标成功：15 条模板，模型 xxx」")
    private String summary;

    @Schema(description = "使用的模型路由")
    private String model;

    @Schema(description = "本次打标结果，每项含 engineTemplateId、tagName")
    private List<AiTagItem> parsed;

    @Schema(description = "单条打标结果")
    @Data
    public static class AiTagItem {
        @Schema(description = "引擎模板ID")
        private Long engineTemplateId;
        @Schema(description = "标签名称")
        private String tagName;
    }
}

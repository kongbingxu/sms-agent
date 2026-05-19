package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 调试沙箱结果 VO。
 * 返回大模型原始 JSON（finalContent）与替换变量后的实际发送内容（content）。
 *
 * @author Generated
 */
@Schema(description = "调试沙箱结果：选中模板ID、AI 原始 JSON、替换变量后的发送内容")
@Data
public class SandboxTestResultVO {

    @Schema(description = "选中的模板的引擎模板 ID，LLM 决策结果；未配置或失败时为 null")
    private Long selectedEngineTemplateId;

    @Schema(description = "AI 决策原始 JSON 字符串，含 thought、selected_strategy、variables、confidence 等")
    private String finalContent;

    @Schema(description = "替换变量后的实际发送内容；校验失败或未选模板时为 null")
    private String content;

    @Schema(description = "AI 决策思考过程 JSON，兼容旧字段，与 finalContent 一致")
    private String llmThought;
}

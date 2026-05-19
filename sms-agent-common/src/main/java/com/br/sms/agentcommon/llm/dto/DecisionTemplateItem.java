package com.br.sms.agentcommon.llm.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 决策场景候选模板项（与 task/web 统一）。
 *
 * @author Generated
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class DecisionTemplateItem {

    /** 模板 ID，即 engine_template_id */
    private Long id;
    /** 模板名称/标签，如 keyName */
    private String label;
    /** 模板内容 body */
    private String content;
    /** 模板变量名列表 */
    private List<String> variables;
}

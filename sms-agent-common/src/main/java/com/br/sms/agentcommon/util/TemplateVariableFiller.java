package com.br.sms.agentcommon.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 模板变量填充：根据 case.variables（JSON）或 Map 替换模板 body 中的 ${varName} 占位符。
 * web 与 task 共用。
 *
 * @author Generated
 */
@Slf4j
public final class TemplateVariableFiller {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\$\\{([^}]+)}");
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private TemplateVariableFiller() {
    }

    /**
     * 从模板 body 中解析变量名集合（${xxx} 中的 xxx）。
     */
    public static Set<String> extractVariableNames(String templateBody) {
        Set<String> names = new LinkedHashSet<>();
        if (templateBody == null || templateBody.isBlank()) {
            return names;
        }
        Matcher m = PLACEHOLDER.matcher(templateBody);
        while (m.find()) {
            names.add(m.group(1).trim());
        }
        return names;
    }

    /**
     * 使用 variables JSON 字符串替换模板内容中的占位符。
     */
    public static String fill(String templateBody, String variablesJson) {
        if (templateBody == null) {
            return "";
        }
        if (variablesJson == null || variablesJson.isBlank()) {
            return templateBody;
        }
        Map<String, Object> map;
        try {
            map = OBJECT_MAPPER.readValue(variablesJson, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.error("解析案件 variables JSON 失败，variablesJson: {}", variablesJson, e);
            return templateBody;
        }
        return fill(templateBody, map);
    }

    /**
     * 使用 Map 替换模板内容中的占位符。
     */
    public static String fill(String templateBody, Map<String, Object> variables) {
        if (templateBody == null) {
            return "";
        }
        if (variables == null || variables.isEmpty()) {
            return templateBody;
        }
        StringBuffer sb = new StringBuffer();
        Matcher m = PLACEHOLDER.matcher(templateBody);
        while (m.find()) {
            String key = m.group(1).trim();
            Object val = variables.get(key);
            String replacement = val != null ? String.valueOf(val) : null;
            if (replacement == null) {
                log.warn("模板变量缺失，key: {}", key);
                replacement = m.group(0);
            }
            m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /**
     * 变量校验：模板所需 key 均存在且非空、填充后无占位符。只填充一次，通过则返回填充后内容。
     * 允许 variables 含多余 key（如 case.variables 的 caseNo、phone），仅校验模板 body 中出现的占位符。
     *
     * @param body      模板 body（含 ${key}）
     * @param variables 变量 Map（可为 null；可含多余 key，仅模板所需 key 参与校验与填充）
     * @return 通过时 success=true 且 filledContent 为填充后内容；不通过时 success=false 且 failReason 为原因
     */
    public static ValidationFillResult validateAndFill(String body, Map<String, Object> variables) {
        if (body == null) {
            return new ValidationFillResult(false, null, "模板 body 为空");
        }
        Set<String> required = extractVariableNames(body);
        Map<String, Object> varMap = variables != null ? variables : new HashMap<>();

        if (!varMap.keySet().containsAll(required)) {
            Set<String> missing = new LinkedHashSet<>(required);
            missing.removeAll(varMap.keySet());
            return new ValidationFillResult(false, null,
                    "变量与模板所需不一致，缺少: " + missing + ", required: " + required);
        }
        for (String key : required) {
            Object v = varMap.get(key);
            if (v == null || (v instanceof String && ((String) v).isBlank())) {
                return new ValidationFillResult(false, null, "变量值为空，key: " + key);
            }
        }
        String filled = fill(body, varMap);
        if (filled != null && filled.contains("${")) {
            return new ValidationFillResult(false, null, "填充后仍含占位符");
        }
        return new ValidationFillResult(true, filled != null ? filled : "", null);
    }

    /**
     * 决策结果校验：未返回模板 id、不在候选集、变量空、变量与模板不一致、填充不完全。
     * 与回复流程、调试沙箱共用。
     *
     * @param selectedTemplateId 大模型返回的选中模板 id（如 engine_template_id）
     * @param candidateIdToBody  候选集：模板 id → 模板 body（仅需参与校验的模板）
     * @param variables         变量 Map（可为 null，内部当 empty 处理）
     * @return 通过时 success=true 且 filledContent 为填充后内容；不通过时 success=false 且 failReason 为原因
     */
    public static ValidationFillResult validateDecisionAndFill(Long selectedTemplateId,
                                                              Map<Long, String> candidateIdToBody,
                                                              Map<String, Object> variables) {
        if (selectedTemplateId == null) {
            return new ValidationFillResult(false, null, "大模型未返回选中模板ID");
        }
        String body = candidateIdToBody != null ? candidateIdToBody.get(selectedTemplateId) : null;
        if (body == null) {
            return new ValidationFillResult(false, null,
                    "选中的模板不在候选集中，selectedEngineTemplateId: " + selectedTemplateId);
        }
        return validateAndFill(body, variables);
    }

    /**
     * 模板填充用变量合并：base 优先，LLM 只补 base 中不存在的 key（同 key 不覆盖）。
     * 与回复流程（case.variables）、调试沙箱（mockVariable）共用。
     *
     * @param baseVariablesJson base 变量 JSON，可为 null 或空
     * @param llmVariables      LLM 返回的 variables
     * @return 合并后的 Map，用于 validateAndFill / validateDecisionAndFill
     */
    public static Map<String, Object> mergeVariablesForFill(String baseVariablesJson, Map<String, Object> llmVariables) {
        Map<String, Object> merged = new HashMap<>();
        if (baseVariablesJson != null && !baseVariablesJson.isBlank()) {
            Map<String, Object> base = JsonUtil.fromJson(baseVariablesJson, new TypeReference<Map<String, Object>>() {});
            if (base != null) {
                merged.putAll(base);
            }
        }
        if (llmVariables != null && !llmVariables.isEmpty()) {
            for (Map.Entry<String, Object> e : llmVariables.entrySet()) {
                if (!merged.containsKey(e.getKey())) {
                    merged.put(e.getKey(), e.getValue());
                }
            }
        }
        return merged;
    }
}

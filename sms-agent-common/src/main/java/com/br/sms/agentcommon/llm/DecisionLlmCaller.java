package com.br.sms.agentcommon.llm;

import com.br.sms.agentcommon.aop.RetryableException;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.llm.dto.DecisionLlmCallResult;
import com.br.sms.agentcommon.llm.dto.LlmDecisionRequest;
import com.br.sms.agentcommon.llm.dto.LlmDecisionResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.ZonedDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 决策场景 LLM 调用：用 Java 对象组 system content，ObjectMapper 只序列化一次。
 * task（客户回复）与 web（沙箱）共用。
 *
 * @author Generated
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DecisionLlmCaller {

    private static final String PROMPT_KEY = "business_rule_prompt";
    private static final String NOW_DATE_KEY = "now_date";
    private static final String USER_PROFILE_KEY = "user_profile";
    private static final String CHAT_HISTORY_KEY = "chat_history";
    private static final String AVAILABLE_TEMPLATES_KEY = "available_strategies";
    private static final String CALL_SUMMARY_KEY = "call_summary";

    /** 东八区北京时间，格式：yyyy-MM-dd HH:mm:ss 星期X，供提示词 {now_date} 占位符使用 */
    private static final DateTimeFormatter NOW_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss EEEE", Locale.SIMPLIFIED_CHINESE);

    private final LlmAppGenerateClient llmAppGenerateClient;
    private final ObjectMapper objectMapper;
    private final AlarmApiClient alarmClient;

    private static final int LOG_JSON_MAX_LEN = 2000;

    /**
     * 使用 request 中的 llmMerchantId；若为空则由调用方先解析并 set 到 request。
     * 返回 Result 含 decision 与 responseCode/responseMessage，便于写 log 的 error_message 及入返参日志。
     */
    public DecisionLlmCallResult call(LlmDecisionRequest request) {
        if (request == null) {
            return new DecisionLlmCallResult(null, null, "请求为空", null, null);
        }
        String llmMerchantId = request.getLlmMerchantId();
        if (llmMerchantId == null || llmMerchantId.isBlank()) {
            log.warn("DecisionLlmCaller: llmMerchantId 为空，跳过调用");
            return new DecisionLlmCallResult(null, null, "llmMerchantId 为空", null, null);
        }
        String systemContent = buildSystemContent(request);
        String userContent = request.getUserContent() != null ? request.getUserContent() : "";
        LlmGenerateRequest genReq = new LlmGenerateRequest();
        genReq.setLlmMerchantId(llmMerchantId);
        genReq.setMessages(List.of(
                message("system", systemContent),
                message("user", userContent)
        ));
        String rawLlmRequestJson = toJsonSafe(genReq);
        log.warn("LLM 决策调用入参 llmMerchantId={}, userContentLen={}, systemContentLen={}, systemContentPreview={}",
                llmMerchantId, userContent.length(), systemContent.length(), truncate(systemContent, LOG_JSON_MAX_LEN));
        LlmGenerateResponse resp;
        try {
            resp = llmAppGenerateClient.generate(genReq);
        } catch (RetryableException e) {
            String retryMsg = String.format("LLM 决策调用重试耗尽仍失败，llmMerchantId: %s", llmMerchantId);
            alarmClient.sendAlarm(retryMsg + " " + e.getMessage(), "LLM调用异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            return new DecisionLlmCallResult(null, null, "LLM 未返回结果或调用失败", rawLlmRequestJson, null);
        }
        String responseCode = resp != null ? resp.getCode() : null;
        String responseMessage = resp != null ? resp.getMessage() : null;
        LlmDecisionResponse decision = mapToDecisionResponse(resp);
        String rawLlmResponseJson = resp != null ? toJsonSafe(resp) : null;
        String respPreview = rawLlmResponseJson != null ? truncate(rawLlmResponseJson, LOG_JSON_MAX_LEN) : "null";
        log.warn("LLM 决策调用返参 code={}, message={}, decisionSelectedTemplateId={}, responsePreview={}",
                responseCode, responseMessage, decision != null ? decision.getSelectedTemplateId() : null, respPreview);
        if (resp == null) {
            return new DecisionLlmCallResult(decision, null, "LLM 未返回结果或调用失败", rawLlmRequestJson, null);
        }
        return new DecisionLlmCallResult(decision, responseCode, responseMessage, rawLlmRequestJson, rawLlmResponseJson);
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return "";
        }

        return (s.length() <= maxLen) ? s : (s.substring(0, maxLen) + "...");
    }

    private String toJsonSafe(Object o) {
        try {
            return objectMapper.writeValueAsString(o);
        } catch (Exception e) {
            return String.valueOf(o);
        }
    }

    /**
     * 与真正调用 LLM 的 system 结构一致，供日志落库等复用。
     * <p>{@code business_rule_prompt} 为编排原文，不在此替换催记；催记仅通过独立字段 {@code call_summary} 传入。</p>
     */
    public static Map<String, Object> buildDecisionSystemContentMap(LlmDecisionRequest request) {
        Map<String, Object> map = new LinkedHashMap<>();
        String rawPrompt = (request != null && request.getBusinessRulePrompt() != null) ? request.getBusinessRulePrompt() : "";
        String callSummary = request != null ? request.getCallSummary() : null;
        map.put(PROMPT_KEY, rawPrompt);
        map.put(NOW_DATE_KEY, formatNowDateBeijing());
        map.put(USER_PROFILE_KEY, request != null && request.getUserProfile() != null ? request.getUserProfile() : Map.of());
        map.put(CHAT_HISTORY_KEY, request != null && request.getChatHistory() != null ? request.getChatHistory() : List.of());
        map.put(AVAILABLE_TEMPLATES_KEY, request != null && request.getAvailableTemplates() != null
                ? request.getAvailableTemplates() : List.of());
        map.put(CALL_SUMMARY_KEY, callSummary != null ? callSummary : "");
        return map;
    }

    /**
     * system content 先组 Map，再序列化一次。含 now_date、call_summary 等。
     */
    private String buildSystemContent(LlmDecisionRequest request) {
        try {
            return objectMapper.writeValueAsString(buildDecisionSystemContentMap(request));
        } catch (JsonProcessingException e) {
            String errorMsg = "决策 system content 序列化失败";
            alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "LLM调用异常", AlarmSendCodeEnum.LLM_INVOKE_ERROR.getCode());
            return "{}";
        }
    }

    /** 当前时间，东八区北京时间，格式：2026-02-16 17:35:08 星期一 */
    private static String formatNowDateBeijing() {
        return ZonedDateTime.now(ZoneId.of("Asia/Shanghai")).format(NOW_DATE_FORMAT);
    }

    private static LlmGenerateRequest.LlmMessage message(String role, String content) {
        LlmGenerateRequest.LlmMessage m = new LlmGenerateRequest.LlmMessage();
        m.setRole(role);
        m.setContent(content);
        return m;
    }

    /**
     * 从 generate 返参映射为 LlmDecisionResponse；当 selectedTemplate 为空时尝试解析 finalContent。
     */
    private LlmDecisionResponse mapToDecisionResponse(LlmGenerateResponse resp) {
        if (resp == null || resp.getData() == null) {
            return null;
        }
        LlmGenerateResponse.LlmGenerateData data = resp.getData();
        LlmGenerateResponse.SelectedTemplate sel = data.getSelectedTemplate();
        LlmDecisionResponse out = new LlmDecisionResponse();
        out.setThought(data.getLlmThought());
        out.setConfidence(data.getConfidence());
        if (sel != null) {
            out.setSelectedTemplateId(sel.getSelectedTemplateId());
            out.setVariables(sel.getVariables());
            return out;
        }
        String rawFinalContent = data.getFinalContent();
        if (rawFinalContent != null && !rawFinalContent.isBlank()) {
            parseFinalContentInto(rawFinalContent, out);
        }
        return out;
    }

    private void parseFinalContentInto(String rawFinalContent, LlmDecisionResponse out) {
        String toParse = stripMarkdownJsonBlock(rawFinalContent);
        if (toParse == null) {
            return;
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> parsed = objectMapper.readValue(toParse, Map.class);
            if (parsed == null) {
                return;
            }
            if (parsed.get("thought") != null) {
                out.setThought(String.valueOf(parsed.get("thought")));
            }
            Object confidenceObj = parsed.get("confidence");
            if (confidenceObj instanceof Number) {
                out.setConfidence(((Number) confidenceObj).doubleValue());
            } else if (confidenceObj instanceof String) {
                String cs = ((String) confidenceObj).trim();
                if (!cs.isEmpty()) {
                    try {
                        out.setConfidence(Double.parseDouble(cs));
                    } catch (NumberFormatException ignored) {
                        // 非法字符串不设置
                    }
                }
            }
            Object sel = parsed.get("selected_strategy");
            if (sel == null) {
                sel = parsed.get("selected_template");
            }
            if (sel instanceof Number) {
                out.setSelectedTemplateId(((Number) sel).longValue());
            } else if (sel instanceof String) {
                String s = ((String) sel).trim();
                if (!s.isEmpty()) {
                    try {
                        out.setSelectedTemplateId(Long.parseLong(s));
                    } catch (NumberFormatException ignored) {
                        // 非数字字符串（如标签名）不设置，避免误解析
                    }
                }
            }
            if (parsed.get("variables") instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> vars = (Map<String, Object>) parsed.get("variables");
                out.setVariables(vars);
            }
        } catch (Exception e) {
            log.warn("解析 finalContent JSON 失败，content={}, e={}", rawFinalContent, e.getMessage());
        }
    }

    private static String stripMarkdownJsonBlock(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        if (s.startsWith("```")) {
            int firstNewline = s.indexOf('\n', 3);
            int contentStart = (firstNewline >= 0) ? (firstNewline + 1) : 3;
            int closing = s.indexOf("```", contentStart);
            if (closing > contentStart) {
                return s.substring(contentStart, closing).trim();
            }
            return s.substring(3).trim();
        }
        return s;
    }
}

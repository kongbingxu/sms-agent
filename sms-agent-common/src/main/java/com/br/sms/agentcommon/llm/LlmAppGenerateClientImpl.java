package com.br.sms.agentcommon.llm;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.br.sms.agentcommon.aop.Retryable;
import com.br.sms.agentcommon.aop.RetryableException;
import com.br.sms.agentcommon.service.SmsAgentDefaultConfigReader;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * LLM 应用接口客户端实现：调用 /voice/llmApp/generate 与 /voice/llmApp/llmMerchants
 * 配置 api.antaios.baseUrl 为空时不发起请求并返回 null。成功判断均为 code == "000000"。
 *
 * @author Generated
 */
@Slf4j
@Component
@Profile("!mock-llm")
public class LlmAppGenerateClientImpl implements LlmAppGenerateClient {

    private static final String GENERATE_PATH = "/voice/llmApp/generate";
    private static final String MERCHANTS_PATH = "/voice/llmApp/llmMerchants";
    /** HTTP 响应超时（秒） */
    private static final int HTTP_RESPONSE_TIMEOUT_SECONDS = 30;

    @Value("${api.antaios.baseUrl:}")
    private String baseUrl;

    private final WebClient.Builder webClientBuilder;
    private final SmsAgentDefaultConfigReader defaultConfigReader;

    public LlmAppGenerateClientImpl(WebClient.Builder webClientBuilder, SmsAgentDefaultConfigReader defaultConfigReader) {
        this.webClientBuilder = webClientBuilder;
        this.defaultConfigReader = defaultConfigReader;
    }

    @Override
    @Retryable
    public LlmGenerateResponse generate(LlmGenerateRequest request) {
        if (request == null) {
            log.warn("LLM generate 入参 request 为空，跳过调用");
            return null;
        }
        LlmGenerateResponse mock = defaultConfigReader.llmMockResponseOrNull();
        if (mock != null) {
            return mock;
        }
        if (baseUrl == null || baseUrl.isBlank()) {
            log.warn("LLM generate api.antaios.baseUrl 未配置，跳过调用");
            return null;
        }
        String url = baseUrl.replaceAll("/$", "") + GENERATE_PATH;
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            Object llmMerchantIdVal = parseLlmMerchantId(request.getLlmMerchantId());
            body.put("llmMerchantId", llmMerchantIdVal != null ? llmMerchantIdVal : request.getLlmMerchantId());
            body.put("messages", request.getMessages() != null ? JSON.toJSONString(request.getMessages()) : "[]");
            log.warn("大模型 generate 接口完整入参: {}", JSON.toJSONString(body));
            String responseBody = webClientBuilder.build()
                    .post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(HTTP_RESPONSE_TIMEOUT_SECONDS))
                    .block();
            if (responseBody == null || responseBody.isBlank()) {
                log.warn("大模型 generate 接口完整返参: null 或空");
                return null;
            }
            log.warn("大模型 generate 接口完整返参: {}", responseBody);
            Map<?, ?> raw = JSON.parseObject(responseBody, Map.class);
            return mapToGenerateResponse(raw);
        } catch (WebClientResponseException e) {
            log.error("LLM generate 调用失败，status: {}, body: {}, error: {}", e.getStatusCode(), e.getResponseBodyAsString(), e.getMessage(), e);
            throw new RetryableException("LLM generate HTTP 非 200", e);
        } catch (RetryableException e) {
            throw e;
        } catch (Exception e) {
            log.error("LLM generate 调用异常, error: {}", e.getMessage(), e);
            throw new RetryableException("LLM generate 调用异常", e);
        }
    }

    @Override
    @Retryable
    public LlmMerchantsResponse listMerchants(LlmMerchantsRequest request) {
        if (request == null) {
            log.warn("LLM listMerchants 入参 request 为空，跳过调用");
            return null;
        }
        if (baseUrl == null || baseUrl.isBlank()) {
            log.warn("LLM llmMerchants api.antaios.baseUrl 未配置，跳过调用");
            return null;
        }
        String url = baseUrl.replaceAll("/$", "") + MERCHANTS_PATH;
        log.warn("大模型 llmMerchants 接口完整入参: url={}, 无请求体", url);
        try {
            String body = webClientBuilder.build()
                    .post()
                    .uri(url)
                    .header("User-Agent", "Apifox/1.0.0 (https://apifox.com)")
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(HTTP_RESPONSE_TIMEOUT_SECONDS))
                    .block();
            if (body == null || body.isBlank()) {
                log.warn("大模型 llmMerchants 接口完整返参: null 或空");
                return null;
            }
            log.warn("大模型 llmMerchants 接口完整返参: {}", body);
            Map<?, ?> raw = JSON.parseObject(body, Map.class);
            return mapToMerchantsResponse(raw);
        } catch (WebClientResponseException e) {
            log.error("LLM llmMerchants 调用失败，status: {}, body: {}, error: {}", e.getStatusCode(), e.getResponseBodyAsString(), e.getMessage(), e);
            throw new RetryableException("LLM llmMerchants HTTP 非 200", e);
        } catch (RetryableException e) {
            throw e;
        } catch (Exception e) {
            log.error("LLM llmMerchants 调用异常, error: {}", e.getMessage(), e);
            throw new RetryableException("LLM llmMerchants 调用异常", e);
        }
    }

    /**
     * 解析 llmMerchantId 为 Long，与接口请求体要求数字类型一致；解析失败则返回 null（调用方可用原字符串）
     */
    private static Long parseLlmMerchantId(String llmMerchantId) {
        if (llmMerchantId == null || llmMerchantId.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(llmMerchantId.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 将网关 data 原样映射为 {@link LlmGenerateResponse.LlmGenerateData}。
     * 不在此处按业务类型解析 {@code finalContent}（如 RULE_GEN 的 Markdown、DECISION 的 JSON）。
     * DECISION 场景：若网关未返回 {@code selectedTemplate}，由 {@link DecisionLlmCaller#call(com.br.sms.agentcommon.llm.dto.LlmDecisionRequest)}
     * 在映射 {@link LlmGenerateResponse} 为 {@link com.br.sms.agentcommon.llm.dto.LlmDecisionResponse} 时解析 {@code finalContent}（与此前通用层 enrich 等价逻辑在该类私有方法中完成）。
     */
    @SuppressWarnings("unchecked")
    private static LlmGenerateResponse mapToGenerateResponse(Map<?, ?> raw) {
        if (raw == null) {
            return null;
        }
        LlmGenerateResponse resp = new LlmGenerateResponse();
        if (raw.get("code") != null) {
            resp.setCode(String.valueOf(raw.get("code")));
        }
        if (raw.get("message") != null) {
            resp.setMessage((String) raw.get("message"));
        }
        if (raw.get("data") instanceof Map) {
            Map<String, Object> data = (Map<String, Object>) raw.get("data");
            LlmGenerateResponse.LlmGenerateData d = new LlmGenerateResponse.LlmGenerateData();
            d.setAppName((String) data.get("appName"));
            d.setAppCode((String) data.get("appCode"));
            if (data.get("llmMerchantId") != null) {
                d.setLlmMerchantId(((Number) data.get("llmMerchantId")).longValue());
            }
            d.setLlmMerchantName((String) data.get("llmMerchantName"));
            d.setFinalContent((String) data.get("finalContent"));
            d.setLlmThought((String) data.get("llmThought"));
            if (data.get("confidence") != null) {
                d.setConfidence(((Number) data.get("confidence")).doubleValue());
            }
            d.setTimestamp((String) data.get("timestamp"));
            if (data.get("selectedTemplate") instanceof Map) {
                Map<String, Object> st = (Map<String, Object>) data.get("selectedTemplate");
                LlmGenerateResponse.SelectedTemplate sel = new LlmGenerateResponse.SelectedTemplate();
                if (st.get("selectedTemplateId") != null) {
                    sel.setSelectedTemplateId(((Number) st.get("selectedTemplateId")).longValue());
                }
                if (st.get("variables") instanceof Map) {
                    sel.setVariables((Map<String, Object>) st.get("variables"));
                }
                d.setSelectedTemplate(sel);
            }
            resp.setData(d);
        }
        return resp;
    }

    @SuppressWarnings("unchecked")
    private static LlmMerchantsResponse mapToMerchantsResponse(Map<?, ?> raw) {
        if (raw == null) {
            return null;
        }
        LlmMerchantsResponse resp = new LlmMerchantsResponse();
        if (raw.get("code") != null) {
            resp.setCode(String.valueOf(raw.get("code")));
        }
        if (raw.get("message") != null) {
            resp.setMessage((String) raw.get("message"));
        }
        Object dataObj = raw.get("data");
        if (dataObj == null) {
            return resp;
        }
        List<Map<String, Object>> list;
        if (dataObj instanceof String) {
            try {
                list = JSON.parseObject((String) dataObj, new TypeReference<List<Map<String, Object>>>() {});
            } catch (Exception e) {
                log.warn("LLM llmMerchants data 解析失败，data 为字符串但非合法 JSON 数组");
                return resp;
            }
        } else if (dataObj instanceof List) {
            list = (List<Map<String, Object>>) dataObj;
        } else {
            return resp;
        }
        if (list == null || list.isEmpty()) {
            return resp;
        }
        List<LlmMerchantsResponse.LlmMerchantItem> items = list.stream()
                .filter(m -> m.get("llmMerchantId") != null)
                .map(m -> {
                    LlmMerchantsResponse.LlmMerchantItem item = new LlmMerchantsResponse.LlmMerchantItem();
                    item.setLlmMerchantId(((Number) m.get("llmMerchantId")).longValue());
                    item.setLlmMerchantName((String) m.get("llmMerchantName"));
                    return item;
                })
                .toList();
        resp.setData(items);
        return resp;
    }
}

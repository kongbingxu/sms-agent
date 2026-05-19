package com.br.sms.agentweb.provider;

import com.br.sms.agentcommon.aop.Retryable;
import com.br.sms.agentcommon.aop.RetryableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

/**
 * 手机号归属地接口客户端：调用短信引擎归属地批量接口，带重试。
 *
 * @author Generated
 */
@Slf4j
@Component
public class PhoneLocationApiClient {

    /** 连接超时（毫秒），默认 10 秒 */
    private static final int CONNECT_TIMEOUT_MS = 10_000;
    /** 读取超时（毫秒），默认 30 秒 */
    private static final int READ_TIMEOUT_MS = 30_000;

    @Value("${api.robotai-support.phoneLocation:}")
    private String locationBatchUrl;

    private final RestTemplate restTemplate = createRestTemplateWithTimeout();

    private static RestTemplate createRestTemplateWithTimeout() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(CONNECT_TIMEOUT_MS);
        factory.setReadTimeout(READ_TIMEOUT_MS);
        return new RestTemplate(factory);
    }

    /**
     * 调用归属地批量接口，HTTP 非 2xx 或异常时抛出 {@link RetryableException} 以触发重试。
     *
     * @param apiCode   商户 apiCode
     * @param phoneList 逗号分隔的手机号列表
     * @return 响应体 JSON 字符串，调用方解析；未配置 URL 或无响应时返回 null
     */
    @Retryable
    public String fetchLocationBatch(String apiCode, String phoneList) {
        if (locationBatchUrl == null || locationBatchUrl.isBlank()) {
            log.warn("归属地接口 URL 未配置");
            return null;
        }
        if (phoneList == null || phoneList.isBlank()) {
            return null;
        }
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("originApiCode", apiCode != null ? apiCode : "");
            form.add("phoneList", phoneList);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            HttpEntity<MultiValueMap<String, String>> entity = new HttpEntity<>(form, headers);
            ResponseEntity<String> response = restTemplate.postForEntity(locationBatchUrl, entity, String.class);
            if (!response.getStatusCode().is2xxSuccessful()) {
                throw new RetryableException("归属地接口 HTTP 非 2xx，status: " + response.getStatusCode());
            }
            return response.getBody();
        } catch (RetryableException e) {
            throw e;
        } catch (Exception e) {
            log.error("归属地批量查询异常, apiCode={}, phoneList={}, error: {}", apiCode, phoneList, e.getMessage(), e);
            throw new RetryableException("归属地接口调用异常，apiCode: " + apiCode, e);
        }
    }
}

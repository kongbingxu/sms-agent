package com.br.sms.agentcommon.marketing;

import com.br.sms.agentcommon.aop.Retryable;
import com.br.sms.agentcommon.aop.RetryableException;
import com.br.sms.agentcommon.marketing.dto.MarketingSmsReportRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * 营销侧短信交互结果上报 HTTP 客户端。
 * URL 由配置 {@code api.robotai-outbound.report} 提供（与各环境 yml 中 robotai-outbound 一致）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MarketingSmsReportHttpClient {

    private static final int HTTP_TIMEOUT_SECONDS = 60;

    /** 与对接文档一致：响应体为字面量 success 表示成功，否则视为失败并触发重试 */
    private static final String RESPONSE_SUCCESS = "success";

    @Value("${api.robotai-outbound.report:}")
    private String reportUrl;

    private final WebClient.Builder webClientBuilder;

    /**
     * POST JSON；仅当配置了 report 地址时发起请求。
     * 成功条件：HTTP 200 且响应体（trim 后）等于 success；否则抛出 {@link RetryableException} 走重试切面默认逻辑。
     */
    @Retryable
    public void postReport(MarketingSmsReportRequest body) {
        if (body == null) {
            log.warn("营销回调请求体为空，跳过");
            return;
        }
        if (reportUrl == null || reportUrl.isBlank()) {
            log.warn("api.robotai-outbound.report 未配置，跳过营销回调");
            return;
        }
        String url = reportUrl.trim();
        long startNanos = System.nanoTime();
        try {
            webClientBuilder.build()
                    .post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .exchangeToMono(response -> {
                        int status = response.statusCode().value();
                        return response.bodyToMono(String.class)
                                .defaultIfEmpty("")
                                .flatMap(raw -> {
                                    String text = raw == null ? "" : raw.trim();
                                    if (status != 200) {
                                        return Mono.error(new RetryableException(
                                                "营销回调 HTTP 非 200: " + status + " body=" + text, null));
                                    }
                                    if (RESPONSE_SUCCESS.equals(text)) {
                                        return Mono.empty();
                                    }
                                    return Mono.error(new RetryableException(
                                            "营销回调响应非 success: body=" + text, null));
                                });
                    })
                    .timeout(Duration.ofSeconds(HTTP_TIMEOUT_SECONDS))
                    .block();
        } catch (RetryableException e) {
            throw e;
        } catch (Exception e) {
            long costMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
            log.error("营销回调调用异常 costMs={} apiCode={} requestId={}: {}",
                    costMs, body.getApiCode(), body.getRequestId(), e.getMessage(), e);
            throw new RetryableException("营销回调调用异常", e);
        }
    }
}

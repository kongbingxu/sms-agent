package com.br.sms.agenttask.provider.impl;

import com.alibaba.fastjson.JSONObject;
import com.br.sms.agentcommon.aop.Retryable;
import com.br.sms.agentcommon.aop.RetryableException;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.service.SmsAgentDefaultConfigReader;
import com.br.sms.agenttask.provider.SmsEngineService;
import com.br.sms.agenttask.provider.dto.EngineTemplateItem;
import com.br.sms.agenttask.provider.dto.SmsSendRequest;
import com.br.sms.agenttask.provider.dto.SmsSendResponse;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 短信引擎服务实现：2.2 发送接口（send2Queue）、2.1 获取模板列表
 */
@Slf4j
@Service
public class SmsEngineServiceImpl implements SmsEngineService {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final TypeReference<List<EngineTemplateItem>> TEMPLATE_LIST_TYPE = new TypeReference<>() {
    };
    /**
     * 短信引擎 HTTP 响应超时（秒）
     */
    private static final int HTTP_RESPONSE_TIMEOUT_SECONDS = 30;
    /**
     * 短信引擎发送接口返回：成功
     */
    private static final String ENGINE_RESULT_SUCCESS = "1";
    /**
     * 短信引擎发送接口返回：报错，需重试
     */
    private static final String ENGINE_RESULT_RETRY = "2";

    @Value("${api.sms-web.send2Queue:}")
    private String sendUrl;

    @Value("${api.sms-web.templateListByType:}")
    private String templateListUrl;

    @Value("${sms-engine.merchantId}")
    private String merchantId;

    @Value("${sms-engine.systemName}")
    private String systemName;

    @Value("${sms-engine.merchantKey}")
    private String merchantKey;

    private final WebClient.Builder webClientBuilder;
    private final AlarmApiClient alarmClient;
    private final SmsAgentDefaultConfigReader defaultConfigReader;

    public SmsEngineServiceImpl(WebClient.Builder webClientBuilder, AlarmApiClient alarmClient,
                                SmsAgentDefaultConfigReader defaultConfigReader) {
        this.webClientBuilder = webClientBuilder;
        this.alarmClient = alarmClient;
        this.defaultConfigReader = defaultConfigReader;
    }

    @Override
    @Retryable
    public SmsSendResponse sendSms(SmsSendRequest request) {
        if (request == null) {
            log.warn("短信引擎 sendSms 入参 request 为空");
            SmsSendResponse resp = new SmsSendResponse();
            resp.setSuccess(false);
            resp.setErrorMessage("请求参数不能为空");
            return resp;
        }
        SmsSendResponse mockResp = buildSmsEngineMockFromBarrier(request);
        if (mockResp != null) {
            return mockResp;
        }
        if (sendUrl == null || sendUrl.isBlank()) {
            log.warn("短信引擎 api.sms-web.send2Queue 未配置");
            SmsSendResponse resp = new SmsSendResponse();
            resp.setSuccess(false);
            resp.setErrorMessage("短信引擎发送接口未配置");
            return resp;
        }
        Map<String, Object> body = buildRequestBody(request);
        try {
            try {
                log.warn("短信引擎 sendSms 接口完整入参: {}", OBJECT_MAPPER.writeValueAsString(body));
            } catch (JsonProcessingException e) {
                log.warn("短信引擎 sendSms 入参序列化失败，requestId: {}", request.getRequestId());
            }
            long timestamp = System.currentTimeMillis();
            String authToken = getAuthToken(timestamp);
            String url = sendUrl + "?timeStamp=" + timestamp + "&merchantId=" + merchantId + "&authToken=" + authToken + "&systemName=" + systemName;
            Map<?, ?> result = webClientBuilder.build()
                    .post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .timeout(Duration.ofSeconds(HTTP_RESPONSE_TIMEOUT_SECONDS))
                    .block();
            SmsSendResponse response = new SmsSendResponse();
            if (result != null) {
                try {
                    String resultJson = OBJECT_MAPPER.writeValueAsString(result);
                    response.setSendResult(resultJson);
                    log.warn("短信引擎 sendSms 接口完整返参: {}", resultJson);
                } catch (JsonProcessingException e) {
                    log.warn("短信引擎返回 result 序列化失败，requestId: {}", request.getRequestId());
                }
                String resultVal = String.valueOf(result.get("result"));
                if (ENGINE_RESULT_SUCCESS.equals(resultVal)) {
                    response.setSuccess(true);
                    response.setExternalMessageId(String.valueOf(result.get("requestId")));
                    return response;
                }
                if (ENGINE_RESULT_RETRY.equals(resultVal)) {
                    throw new RetryableException("短信引擎返回 result=2(报错)，requestId: " + request.getRequestId());
                }
                response.setSuccess(false);
            } else {
                response.setSuccess(false);
                log.warn("短信引擎 sendSms 接口完整返参: null");
            }
            return response;
        } catch (WebClientResponseException e) {
            String msg = String.format("短信引擎调用失败，status: %s, body: %s, requestId: %s", e.getStatusCode(), e.getResponseBodyAsString(),
                    request.getRequestId());
            AlarmApiClient.logErrorAndAlarm(log, alarmClient, msg, "短信引擎发送异常", AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode(), e);
            throw new RetryableException("短信引擎 HTTP 非 200，requestId: " + request.getRequestId(), e);
        } catch (RetryableException e) {
            throw e;
        } catch (Exception e) {
            String msg = String.format("短信引擎调用异常，requestId: %s", request.getRequestId());
            AlarmApiClient.logErrorAndAlarm(log, alarmClient, msg, "短信引擎发送异常", AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode(), e);
            throw new RetryableException("短信引擎调用异常，requestId: " + request.getRequestId(), e);
        }
    }

    private SmsSendResponse buildSmsEngineMockFromBarrier(SmsSendRequest request) {
        JSONObject sms = defaultConfigReader.smsEngineMockPayloadOrNull();
        if (sms == null) {
            return null;
        }
        SmsSendResponse response = new SmsSendResponse();
        String resultJson = sms.toJSONString();
        response.setSendResult(resultJson);
        Object resultObj = sms.get("result");
        String resultVal = resultObj != null ? String.valueOf(resultObj) : "";
        if (ENGINE_RESULT_SUCCESS.equals(resultVal)) {
            response.setSuccess(true);
            Object rid = sms.get("requestId");
            response.setExternalMessageId(rid != null ? String.valueOf(rid) : request.getRequestId());
        } else {
            response.setSuccess(false);
            Object reason = sms.get("reason");
            response.setErrorMessage(reason != null ? String.valueOf(reason) : "QA mock result!=1");
        }
        return response;
    }

    private Map<String, Object> buildRequestBody(SmsSendRequest request) {
        Map<String, Object> root = new HashMap<>();
        root.put("requestId", request.getRequestId());

        Map<String, Object> condition = new HashMap<>();
        condition.put("areaProvince", request.getAreaProvince() != null ? request.getAreaProvince() : "unknown");
        condition.put("areaCity", request.getAreaCity() != null ? request.getAreaCity() : "unknown");
        condition.put("telOperatorType", request.getTelOperatorType() != null ? request.getTelOperatorType() : 0);
        Map<String, Object> notify = new HashMap<>();
        notify.put("apicode", request.getApiCode());
        notify.put("compId", request.getCompId());
        notify.put("sendTo", request.getPhone());
        notify.put("content", request.getContent());
        notify.put("templateKey", request.getTemplateKey());
        notify.put("templateId", request.getTemplateId() != null ? request.getTemplateId().intValue() : 0);
        notify.put("data", request.getVariables() != null ? request.getVariables() : Collections.emptyMap());
        notify.put("condition", condition);
        root.put("notifyList", Collections.singletonList(notify));
        return root;
    }

    @Override
    @Retryable
    public List<EngineTemplateItem> fetchTemplateList(String apiCode) {
        if (templateListUrl == null || templateListUrl.isBlank()) {
            log.warn("短信引擎 api.sms-web.templateListByType 未配置");
            return Collections.emptyList();
        }
        try {
            long timestamp = System.currentTimeMillis();
            String authToken = getAuthToken(timestamp);
            String uri = templateListUrl + "?timeStamp=" + timestamp + "&merchantId=" + merchantId
                    + "&authToken=" + authToken + "&systemName=" + systemName + "&type=1&apiCode=" + apiCode;

            Map<?, ?> result = webClientBuilder.build()
                    .get()
                    .uri(uri)
                    .retrieve()
                    .bodyToMono(Map.class)
                    .timeout(Duration.ofSeconds(HTTP_RESPONSE_TIMEOUT_SECONDS))
                    .block();

            if (result == null) {
                return Collections.emptyList();
            }
            Boolean success = (Boolean) result.get("success");
            if (Boolean.FALSE.equals(success)) {
                log.warn("短信引擎模板列表接口返回失败，apiCode: {}, reason: {}", apiCode, result.get("reason"));
                return Collections.emptyList();
            }
            Object content = result.get("content");
            if (content == null || !(content instanceof String)) {
                return Collections.emptyList();
            }
            String contentStr = (String) content;
            if (contentStr.isBlank()) {
                return Collections.emptyList();
            }
            List<EngineTemplateItem> list = OBJECT_MAPPER.readValue(contentStr, TEMPLATE_LIST_TYPE);
            return list != null ? list : Collections.emptyList();
        } catch (WebClientResponseException e) {
            String msg = String.format("短信引擎模板列表调用失败，apiCode: %s, status: %s, body: %s", apiCode, e.getStatusCode(), e.getResponseBodyAsString());
            AlarmApiClient.logErrorAndAlarm(log, alarmClient, msg, "短信引擎模板列表异常", AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode(), e);
            throw new RetryableException("短信引擎模板列表 HTTP 非 200，apiCode: " + apiCode, e);
        } catch (NoSuchAlgorithmException e) {
            String msg = String.format("生成 authToken 失败（环境不支持 MD5），apiCode: %s", apiCode);
            AlarmApiClient.logErrorAndAlarm(log, alarmClient, msg, "短信引擎模板列表异常", AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode(), e);
            throw new RuntimeException("生成 authToken 失败，apiCode: " + apiCode, e);
        } catch (RetryableException e) {
            throw e;
        } catch (Exception e) {
            String msg = String.format("短信引擎模板列表调用失败，apiCode: %s", apiCode);
            AlarmApiClient.logErrorAndAlarm(log, alarmClient, msg, "短信引擎模板列表异常", AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode(), e);
            throw new RetryableException("短信引擎模板列表调用失败，apiCode: " + apiCode, e);
        }
    }

    private String getAuthToken(long timestamp) throws NoSuchAlgorithmException {
        String content = merchantId + "&" + timestamp + "&" + merchantKey;
        MessageDigest md = MessageDigest.getInstance("MD5");
        byte[] digest = md.digest(content.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : digest) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

}

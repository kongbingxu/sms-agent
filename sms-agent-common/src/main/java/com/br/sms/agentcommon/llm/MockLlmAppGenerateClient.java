package com.br.sms.agentcommon.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Mock LLM 客户端：在 profile=mock-llm 时使用，根据请求内容返回合规的 mock 响应，
 * 用于自测/联调时验证「组装请求」与「解析响应」逻辑，不依赖真实 LLM 接口。
 *
 * @author Generated
 */
@Slf4j
@Component
@Profile("mock-llm")
public class MockLlmAppGenerateClient implements LlmAppGenerateClient {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Override
    public LlmGenerateResponse generate(LlmGenerateRequest request) {
        if (request == null || request.getMessages() == null || request.getMessages().isEmpty()) {
            return null;
        }
        String systemContent = "";
        String userContent = "";
        for (LlmGenerateRequest.LlmMessage m : request.getMessages()) {
            if ("system".equalsIgnoreCase(m.getRole()) && m.getContent() != null) {
                systemContent = m.getContent();
                break;
            }
        }
        for (LlmGenerateRequest.LlmMessage m : request.getMessages()) {
            if ("user".equalsIgnoreCase(m.getRole()) && m.getContent() != null) {
                userContent = m.getContent();
                break;
            }
        }

        if (systemContent.contains("## 候选模板") || systemContent.contains("## 用户画像") || systemContent.contains("available_templates")) {
            return buildDecisionMockResponse(systemContent, userContent);
        }
        if ((systemContent.contains("打标") || systemContent.contains("标签")) && userContent != null && userContent.trim().startsWith("[")) {
            return buildTaggingMockResponse(userContent);
        }
        return buildRuleGenMockResponse();
    }

    @Override
    public LlmMerchantsResponse listMerchants(LlmMerchantsRequest request) {
        LlmMerchantsResponse resp = new LlmMerchantsResponse();
        resp.setCode("000000");
        resp.setMessage("ok");
        List<LlmMerchantsResponse.LlmMerchantItem> list = new ArrayList<>();
        LlmMerchantsResponse.LlmMerchantItem item = new LlmMerchantsResponse.LlmMerchantItem();
        item.setLlmMerchantId(20240788L);
        item.setLlmMerchantName("Mock模型");
        list.add(item);
        resp.setData(list);
        return resp;
    }

    private static LlmGenerateResponse buildDecisionMockResponse(String systemContent, String userContent) {
        Long selectedId = 20001L;
        try {
            if (systemContent.contains("\"id\":")) {
                int idx = systemContent.indexOf("\"id\":");
                if (idx >= 0) {
                    int start = idx + 5;
                    int end = start;
                    while (end < systemContent.length() && (Character.isDigit(systemContent.charAt(end)) || systemContent.charAt(end) == '-')) {
                        end++;
                    }
                    if (end > start) {
                        selectedId = Long.parseLong(systemContent.substring(start, end).trim());
                    }
                }
            }
        } catch (Exception ignored) {
            // use default
        }
        Map<String, Object> variables = new LinkedHashMap<>();
        variables.put("customer_name", "张三");
        variables.put("amount", userContent != null && userContent.contains("还款") ? "5000" : "3000");

        LlmGenerateResponse resp = new LlmGenerateResponse();
        resp.setCode("000000");
        resp.setMessage("ok");
        LlmGenerateResponse.LlmGenerateData data = new LlmGenerateResponse.LlmGenerateData();
        data.setFinalContent(String.format("{\"thought\":\"Mock决策：根据用户输入选择模板\",\"selected_strategy\":%d,\"variables\":{\"customer_name\":\"张三\",\"amount\":\"%s\"},\"confidence\":0.95}",
                selectedId, variables.get("amount")));
        data.setLlmThought("Mock决策：根据用户输入选择模板");
        data.setConfidence(0.95);
        LlmGenerateResponse.SelectedTemplate sel = new LlmGenerateResponse.SelectedTemplate();
        sel.setSelectedTemplateId(selectedId);
        sel.setVariables(variables);
        data.setSelectedTemplate(sel);
        resp.setData(data);
        return resp;
    }

    @SuppressWarnings("unchecked")
    private static LlmGenerateResponse buildTaggingMockResponse(String userContent) {
        Map<String, String> tagMap = new LinkedHashMap<>();
        try {
            if (userContent != null && userContent.trim().startsWith("[")) {
                List<Map<String, Object>> list = OBJECT_MAPPER.readValue(userContent, List.class);
                for (int i = 0; i < list.size(); i++) {
                    Map<String, Object> o = list.get(i);
                    Object id = o.get("id");
                    if (id != null) {
                        long eid = id instanceof Number ? ((Number) id).longValue() : Long.parseLong(id.toString());
                        tagMap.put(String.valueOf(eid), "Mock标签-" + (i + 1));
                    }
                }
            }
        } catch (Exception e) {
            tagMap.put("20001", "身份核验");
            tagMap.put("20002", "还款提醒");
        }
        if (tagMap.isEmpty()) {
            tagMap.put("20001", "身份核验");
            tagMap.put("20002", "还款提醒");
        }

        try {
            String finalContent = OBJECT_MAPPER.writeValueAsString(tagMap);
            LlmGenerateResponse resp = new LlmGenerateResponse();
            resp.setCode("000000");
            resp.setMessage("ok");
            LlmGenerateResponse.LlmGenerateData data = new LlmGenerateResponse.LlmGenerateData();
            data.setFinalContent(finalContent);
            resp.setData(data);
            return resp;
        } catch (Exception e) {
            return null;
        }
    }

    private static LlmGenerateResponse buildRuleGenMockResponse() {
        LlmGenerateResponse resp = new LlmGenerateResponse();
        resp.setCode("000000");
        resp.setMessage("ok");
        LlmGenerateResponse.LlmGenerateData data = new LlmGenerateResponse.LlmGenerateData();
        data.setFinalContent("# Mock 业务规则\n\n## 已选模板\n根据当前勾选模板生成的规则说明。\n\n- 身份核验类\n- 还款提醒类\n- 风控静默类");
        resp.setData(data);
        return resp;
    }
}

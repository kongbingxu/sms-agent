package com.br.sms.agenttask.provider.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.br.sms.agentcommon.entity.SmsAgentPromptRoute;
import com.br.sms.agentcommon.llm.DecisionLlmCaller;
import com.br.sms.agentcommon.llm.LlmAppGenerateClient;
import com.br.sms.agentcommon.llm.LlmGenerateRequest;
import com.br.sms.agentcommon.llm.LlmGenerateResponse;
import com.br.sms.agentcommon.llm.dto.DecisionLlmCallResult;
import com.br.sms.agentcommon.llm.dto.LlmDecisionRequest;
import com.br.sms.agentcommon.llm.dto.LlmDecisionResponse;
import com.br.sms.agentcommon.mapper.SmsAgentPromptRouteMapper;
import com.br.sms.agenttask.provider.dto.LlmSummaryRequest;
import com.br.sms.agenttask.provider.dto.LlmSummaryResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * LlmServiceImpl 单元测试：decision/summary/tagging/ruleGen 与 resolveLlmMerchantId、generate 映射
 */
@ExtendWith(MockitoExtension.class)
class LlmServiceImplTest {

    @Mock
    private DecisionLlmCaller decisionLlmCaller;
    @Mock
    private LlmAppGenerateClient llmAppGenerateClient;
    @Mock
    private SmsAgentPromptRouteMapper promptRouteMapper;

    @InjectMocks
    private LlmServiceImpl llmService;

    @Test
    @DisplayName("decision：无路由时返回 Result 且 decision 为 null")
    void decision_noRoute_returnsResultWithNullDecision() {
        when(promptRouteMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);

        LlmDecisionRequest request = new LlmDecisionRequest();
        request.setAgentConfigId(1L);
        request.setBusinessRulePrompt("rule");
        request.setUserProfile(Map.of());
        request.setChatHistory(List.of());
        request.setAvailableTemplates(List.of());
        request.setUserContent("");

        DecisionLlmCallResult result = llmService.decision(request);

        assertThat(result).isNotNull();
        assertThat(result.getDecision()).isNull();
    }

    @Test
    @DisplayName("decision：有路由时委托 DecisionLlmCaller 并返回其结果")
    void decision_hasRoute_delegatesToCallerAndReturns() {
        SmsAgentPromptRoute route = new SmsAgentPromptRoute();
        route.setLlmMerchantId("20240788");
        when(promptRouteMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(route);

        LlmDecisionResponse expected = new LlmDecisionResponse();
        expected.setSelectedTemplateId(20001L);
        expected.setVariables(Map.of("name", "张三"));
        expected.setThought("thought");
        expected.setConfidence(0.95);
        when(decisionLlmCaller.call(any(LlmDecisionRequest.class))).thenReturn(new DecisionLlmCallResult(expected, "000000", null, null, null));

        LlmDecisionRequest request = new LlmDecisionRequest();
        request.setAgentConfigId(1L);
        request.setBusinessRulePrompt("rule");
        request.setUserProfile(Map.of());
        request.setChatHistory(List.of());
        request.setAvailableTemplates(List.of());
        request.setUserContent("用户回复内容");

        DecisionLlmCallResult result = llmService.decision(request);

        assertThat(result).isNotNull();
        assertThat(result.getDecision()).isNotNull();
        assertThat(result.getDecision().getSelectedTemplateId()).isEqualTo(20001L);
        assertThat(result.getDecision().getVariables()).containsEntry("name", "张三");
        assertThat(result.getDecision().getThought()).isEqualTo("thought");
        assertThat(result.getDecision().getConfidence()).isEqualTo(0.95);

        ArgumentCaptor<LlmDecisionRequest> captor = ArgumentCaptor.forClass(LlmDecisionRequest.class);
        verify(decisionLlmCaller).call(captor.capture());
        assertThat(captor.getValue().getLlmMerchantId()).isEqualTo("20240788");
        assertThat(captor.getValue().getUserContent()).isEqualTo("用户回复内容");
    }

    @Test
    @DisplayName("decision：caller 返回 Result 且 decision 为 null")
    void decision_callerReturnsResultWithNullDecision() {
        SmsAgentPromptRoute route = new SmsAgentPromptRoute();
        route.setLlmMerchantId("20240788");
        when(promptRouteMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(route);
        when(decisionLlmCaller.call(any(LlmDecisionRequest.class))).thenReturn(new DecisionLlmCallResult(null, null, "LLM 未返回", null, null));

        LlmDecisionRequest request = new LlmDecisionRequest();
        request.setAgentConfigId(1L);
        request.setBusinessRulePrompt("rule");
        request.setUserContent("");

        DecisionLlmCallResult result = llmService.decision(request);

        assertThat(result).isNotNull();
        assertThat(result.getDecision()).isNull();
    }

    @Test
    @DisplayName("summary：有路由且 client 返回 finalContent 时映射为 LlmSummaryResponse")
    void summary_hasRoute_andClientReturns_mapsToResponse() {
        SmsAgentPromptRoute route = new SmsAgentPromptRoute();
        route.setLlmMerchantId("20240788");
        when(promptRouteMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(route);

        LlmGenerateResponse genResp = new LlmGenerateResponse();
        LlmGenerateResponse.LlmGenerateData data = new LlmGenerateResponse.LlmGenerateData();
        data.setFinalContent("会话摘要内容");
        genResp.setData(data);
        when(llmAppGenerateClient.generate(any(LlmGenerateRequest.class))).thenReturn(genResp);

        LlmSummaryRequest request = new LlmSummaryRequest();
        request.setAgentConfigId(1L);
        request.setSummaryPrompt("总结提示词");
        request.setMessages(List.of());

        LlmSummaryResponse result = llmService.summary(request);

        assertThat(result).isNotNull();
        assertThat(result.getSummary()).isEqualTo("会话摘要内容");
    }

    @Test
    @DisplayName("tagging：有路由且 client 返回 finalContent 时返回该字符串")
    void tagging_hasRoute_returnsFinalContent() {
        SmsAgentPromptRoute route = new SmsAgentPromptRoute();
        route.setLlmMerchantId("20240788");
        when(promptRouteMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(route);

        LlmGenerateResponse genResp = new LlmGenerateResponse();
        LlmGenerateResponse.LlmGenerateData data = new LlmGenerateResponse.LlmGenerateData();
        data.setFinalContent("{\"1735161048474249216\":\"身份核验-首问\"}");
        genResp.setData(data);
        when(llmAppGenerateClient.generate(any(LlmGenerateRequest.class))).thenReturn(genResp);

        String result = llmService.tagging(1L, "[{\"id\":1735161048474249216,\"content\":\"xxx\"}]", "打标提示词");

        assertThat(result).isEqualTo("{\"1735161048474249216\":\"身份核验-首问\"}");
    }

    @Test
    @DisplayName("tagging：agentConfigId 为 null 时返回 null")
    void tagging_noAgentConfigId_returnsNull() {
        String result = llmService.tagging(null, "[]", "prompt");
        assertThat(result).isNull();
    }

    @Test
    @DisplayName("ruleGen：有路由且 client 返回 finalContent 时返回该字符串")
    void ruleGen_hasRoute_returnsFinalContent() {
        SmsAgentPromptRoute route = new SmsAgentPromptRoute();
        route.setLlmMerchantId("20240788");
        when(promptRouteMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(route);

        LlmGenerateResponse genResp = new LlmGenerateResponse();
        LlmGenerateResponse.LlmGenerateData data = new LlmGenerateResponse.LlmGenerateData();
        data.setFinalContent("# 业务规则\n\n## Part 1\n 内容");
        genResp.setData(data);
        when(llmAppGenerateClient.generate(any(LlmGenerateRequest.class))).thenReturn(genResp);

        String userContent = "[{\"tag\":\"身份核验-首问\",\"content\":\"模板内容\"}]";
        String result = llmService.ruleGen(1L, "场景", "规则生成提示词", userContent);

        assertThat(result).isEqualTo("# 业务规则\n\n## Part 1\n 内容");
    }
}

package com.br.sms.agentweb.service.impl;

import com.br.sms.agentcommon.common.enums.LlmRouteModeEnum;
import com.br.sms.agentcommon.llm.DecisionLlmCaller;
import com.br.sms.agentcommon.llm.LlmAppGenerateClient;
import com.br.sms.agentcommon.llm.LlmGenerateRequest;
import com.br.sms.agentcommon.llm.LlmGenerateResponse;
import com.br.sms.agentcommon.llm.dto.DecisionLlmCallResult;
import com.br.sms.agentcommon.llm.dto.LlmDecisionRequest;
import com.br.sms.agentcommon.llm.dto.LlmDecisionResponse;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.entity.SmsStrategy;
import com.br.sms.agentcommon.mapper.SmsAgentConfigMapper;
import com.br.sms.agentcommon.mapper.SmsAgentConfigSnapshotMapper;
import com.br.sms.agentcommon.mapper.SmsAgentDefaultConfigMapper;
import com.br.sms.agentcommon.mapper.SmsAgentPromptRouteMapper;
import com.br.sms.agentcommon.mapper.SmsLlmLogMapper;
import com.br.sms.agentcommon.mapper.SmsLlmModelMapper;
import com.br.sms.agentcommon.mapper.SmsStrategyMapper;
import com.br.sms.agentcommon.mapper.SmsTemplateMapper;
import com.br.sms.agentcommon.mapper.SmsTemplateTagBindingMapper;
import com.br.sms.agentweb.dto.RuleGenerateDTO;
import com.br.sms.agentweb.dto.SandboxTestDTO;
import com.br.sms.agentweb.dto.SandboxTestDTO.SandboxTemplateItem;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * AgentConfigServiceImpl 单元测试：generateBusinessRule、debugSandbox 的 LLM 与未配置分支
 */
@ExtendWith(MockitoExtension.class)
class AgentConfigServiceImplTest {

    @Mock
    private SmsAgentConfigMapper agentConfigMapper;
    @Mock
    private SmsAgentPromptRouteMapper promptRouteMapper;
    @Mock
    private SmsTemplateTagBindingMapper templateTagBindingMapper;
    @Mock
    private SmsStrategyMapper strategyMapper;
    @Mock
    private SmsTemplateMapper templateMapper;
    @Mock
    private SmsAgentConfigSnapshotMapper agentConfigSnapshotMapper;
    @Mock
    private SmsAgentDefaultConfigMapper defaultConfigMapper;
    @Mock
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    @Mock
    private DecisionLlmCaller decisionLlmCaller;
    @Mock
    private LlmAppGenerateClient llmAppGenerateClient;
    @Mock
    private SmsLlmModelMapper llmModelMapper;
    @Mock
    private SmsLlmLogMapper llmLogMapper;
    @Mock
    private AlarmApiClient alarmClient;

    @InjectMocks
    private AgentConfigServiceImpl agentConfigService;

    private static SandboxTemplateItem sandboxTemplateItem() {
        SandboxTemplateItem t = new SandboxTemplateItem();
        t.setEngineTemplateId(20001L);
        t.setKeyName("K");
        t.setBody("B");
        return t;
    }

    @Test
    @DisplayName("generateBusinessRule：未传 route 或 route_mode=1 时未传 llm_merchant_id 时抛异常")
    void generateBusinessRule_noRoute_throws() {
        RuleGenerateDTO dto = new RuleGenerateDTO();
        dto.setRuleGenPrompt("# Role\n规则生成");
        RuleGenerateDTO.TemplateTagItem item = new RuleGenerateDTO.TemplateTagItem();
        item.setTagName("标签");
        item.setTemplateName("模板名");
        item.setTemplateContent("内容");
        dto.setBindings(List.of(item));
        dto.setRoute(null);

        assertThatThrownBy(() -> agentConfigService.generateBusinessRule(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("llm_merchant_id 必填");
    }

    @Test
    @DisplayName("generateBusinessRule：route_mode=1 且未传 llm_merchant_id 时抛异常")
    void generateBusinessRule_routeMode1_noLlmMerchantId_throws() {
        RuleGenerateDTO dto = new RuleGenerateDTO();
        dto.setRuleGenPrompt("# Role\n规则");
        dto.setBindings(List.of(createTemplateTagItem("标签", "内容")));
        RuleGenerateDTO.RouteFields route = new RuleGenerateDTO.RouteFields();
        route.setRouteMode(LlmRouteModeEnum.AI_ENGINE.getCode());
        route.setLlmMerchantId(null);
        dto.setRoute(route);

        assertThatThrownBy(() -> agentConfigService.generateBusinessRule(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("llm_merchant_id 必填");
    }

    private static RuleGenerateDTO.TemplateTagItem createTemplateTagItem(String tagName, String content) {
        RuleGenerateDTO.TemplateTagItem item = new RuleGenerateDTO.TemplateTagItem();
        item.setTagName(tagName);
        item.setTemplateContent(content);
        return item;
    }

    private static SmsStrategy sandboxStrategy() {
        SmsStrategy s = new SmsStrategy();
        s.setId(1L);
        s.setApiCode("test_api");
        s.setAgentConfigId(100L);
        return s;
    }

    @Test
    @DisplayName("debugSandbox：strategyId 为空时抛异常")
    void debugSandbox_noStrategyId_throws() {
        SandboxTestDTO dto = new SandboxTestDTO();
        dto.setStrategyId(null);
        dto.setRouteMode(LlmRouteModeEnum.AI_ENGINE.getCode());
        dto.setLlmMerchantId("x");
        dto.setBusinessRulePrompt("规则");
        dto.setUserInput("用户输入");
        dto.setTemplateList(List.of());

        assertThatThrownBy(() -> agentConfigService.debugSandbox(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("策略ID不能为空");
    }

    @Test
    @DisplayName("generateBusinessRule：传 route(llmMerchantId) 且 client 返回 finalContent 时返回 LLM 结果")
    void generateBusinessRule_hasRoute_andClientReturns_returnsFinalContent() {
        LlmGenerateResponse genResp = new LlmGenerateResponse();
        LlmGenerateResponse.LlmGenerateData data = new LlmGenerateResponse.LlmGenerateData();
        data.setFinalContent("# 生成的业务规则\n\n## Part 1");
        genResp.setData(data);
        when(llmAppGenerateClient.generate(any(LlmGenerateRequest.class))).thenReturn(genResp);

        RuleGenerateDTO dto = new RuleGenerateDTO();
        dto.setRuleGenPrompt("# Role\n规则");
        RuleGenerateDTO.TemplateTagItem item = new RuleGenerateDTO.TemplateTagItem();
        item.setTagName("标签");
        item.setTemplateContent("模板内容");
        dto.setBindings(List.of(item));
        RuleGenerateDTO.RouteFields route = new RuleGenerateDTO.RouteFields();
        route.setRouteMode(LlmRouteModeEnum.AI_ENGINE.getCode());
        route.setLlmMerchantId("20240788");
        route.setLlmMerchantName("mock-model");
        dto.setRoute(route);

        String result = agentConfigService.generateBusinessRule(dto);

        assertThat(result).isEqualTo("# 生成的业务规则\n\n## Part 1");
        ArgumentCaptor<LlmGenerateRequest> captor = ArgumentCaptor.forClass(LlmGenerateRequest.class);
        verify(llmAppGenerateClient).generate(captor.capture());
        assertThat(captor.getValue().getLlmMerchantId()).isEqualTo("20240788");
        assertThat(captor.getValue().getMessages()).hasSize(2);
        assertThat(captor.getValue().getMessages().get(0).getContent()).contains("规则");
    }

    @Test
    @DisplayName("debugSandbox：route_mode=1 且未传 llm_merchant_id 时抛异常")
    void debugSandbox_routeMode1_noLlmMerchantId_throws() {
        when(strategyMapper.selectById(eq(1L))).thenReturn(sandboxStrategy());
        SandboxTestDTO dto = new SandboxTestDTO();
        dto.setStrategyId(1L);
        dto.setRouteMode(LlmRouteModeEnum.AI_ENGINE.getCode());
        dto.setLlmMerchantId(null);
        dto.setBusinessRulePrompt("规则");
        dto.setUserInput("用户输入");
        dto.setTemplateList(List.of(sandboxTemplateItem()));

        assertThatThrownBy(() -> agentConfigService.debugSandbox(dto))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("llm_merchant_id 必填");
    }

    @Test
    @DisplayName("debugSandbox：传 llmMerchantId 且 caller 返回 null 时返回未配置结果")
    void debugSandbox_hasLlmMerchantId_noCallerReturn_returnsUnconfiguredResult() {
        when(strategyMapper.selectById(eq(1L))).thenReturn(sandboxStrategy());
        when(decisionLlmCaller.call(any(LlmDecisionRequest.class))).thenReturn(null);

        SandboxTestDTO dto = new SandboxTestDTO();
        dto.setStrategyId(1L);
        dto.setRouteMode(LlmRouteModeEnum.AI_ENGINE.getCode());
        dto.setLlmMerchantId("20240788");
        dto.setUserInput("用户输入");
        dto.setBusinessRulePrompt("规则");
        dto.setMockVariable("{}");
        dto.setTemplateList(List.of(sandboxTemplateItem()));

        LlmDecisionResponse result = agentConfigService.debugSandbox(dto);

        assertThat(result).isNotNull();
        assertThat(result.getSelectedTemplateId()).isNull();
        assertThat(result.getThought()).contains("LLM 未返回结果");
    }

    @Test
    @DisplayName("debugSandbox：传 llmMerchantId 且 caller 返回决策时返回统一 VO")
    void debugSandbox_hasLlmMerchantId_andCallerReturns_returnsLlmResult() {
        when(strategyMapper.selectById(eq(1L))).thenReturn(sandboxStrategy());
        LlmDecisionResponse decisionResp = new LlmDecisionResponse();
        decisionResp.setSelectedTemplateId(20001L);
        decisionResp.setVariables(Map.of("k", "v"));
        decisionResp.setThought("思考过程");
        decisionResp.setConfidence(0.9);
        when(decisionLlmCaller.call(any(LlmDecisionRequest.class)))
                .thenReturn(new DecisionLlmCallResult(decisionResp, "000000", null, null, null));

        SandboxTestDTO dto = new SandboxTestDTO();
        dto.setStrategyId(1L);
        dto.setRouteMode(LlmRouteModeEnum.AI_ENGINE.getCode());
        dto.setLlmMerchantId("20240788");
        dto.setUserInput("用户输入");
        dto.setBusinessRulePrompt("rule");
        dto.setMockVariable("{}");
        dto.setTemplateList(List.of(sandboxTemplateItem()));

        LlmDecisionResponse result = agentConfigService.debugSandbox(dto);

        assertThat(result).isNotNull();
        assertThat(result.getSelectedTemplateId()).isEqualTo(20001L);
        assertThat(result.getThought()).isEqualTo("思考过程");
        assertThat(result.getContent()).isEqualTo("B");
    }
}

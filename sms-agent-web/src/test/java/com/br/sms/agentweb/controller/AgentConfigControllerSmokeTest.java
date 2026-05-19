package com.br.sms.agentweb.controller;

import com.br.sms.agentcommon.common.enums.LlmRouteModeEnum;
import com.br.sms.agentcommon.common.enums.TagSourceEnum;
import com.br.sms.agentweb.dto.AgentConfigDTO;
import com.br.sms.agentweb.dto.AgentConfigLoadVO;
import com.br.sms.agentweb.dto.RuleGenerateDTO;
import com.br.sms.agentweb.dto.SandboxTestDTO;
import com.br.sms.agentcommon.llm.dto.LlmDecisionResponse;
import com.br.sms.agentweb.dto.TemplateWithBindingVO;
import com.br.sms.agentweb.service.AgentConfigService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Agent 编排配置接口测试（加载/保存/生成业务规则/调试沙箱）
 */
@org.springframework.boot.test.context.SpringBootTest(
        webEnvironment = org.springframework.boot.test.context.SpringBootTest.WebEnvironment.MOCK,
        classes = {
                AgentConfigController.class,
                com.br.sms.agentweb.config.GlobalExceptionHandler.class,
                org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration.class,
                org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration.class,
                org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration.class
        }
)
@AutoConfigureMockMvc
class AgentConfigControllerSmokeTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private AgentConfigService agentConfigService;

    // ==================== 加载编排配置 ====================

    @Nested
    @DisplayName("加载编排配置")
    class LoadTests {

        @Test
        @DisplayName("TC-A-LOAD-001 按 strategyId 加载 - 有编排配置时返回 code=1 及 data")
        void loadByStrategyId_success() throws Exception {
            AgentConfigLoadVO vo = new AgentConfigLoadVO();
            vo.setId(10L);
            vo.setInitialEngineTemplateId(100L);
            vo.setTaggingPrompt("打标词");
            vo.setTemplates(Collections.emptyList());
            when(agentConfigService.loadByStrategyId(1L)).thenReturn(vo);

            ResultActions result = mockMvc.perform(get("/api/v1/agent-config/load").param("strategyId", "1"));

            result.andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.id").value(10))
                    .andExpect(jsonPath("$.data.initialEngineTemplateId").value(100))
                    .andExpect(jsonPath("$.data.taggingPrompt").value("打标词"));
            verify(agentConfigService).loadByStrategyId(1L);
        }

        @Test
        @DisplayName("TC-A-LOAD-002 按 strategyId 加载 - 策略不存在时返回 code=0")
        void loadByStrategyId_strategyNotExist() throws Exception {
            when(agentConfigService.loadByStrategyId(99999L)).thenReturn(null);

            mockMvc.perform(get("/api/v1/agent-config/load").param("strategyId", "99999"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("0"))
                    .andExpect(jsonPath("$.message").value("策略不存在"));
        }

        @Test
        @DisplayName("TC-A-LOAD-003 按 strategyId 加载 - 有编排时返回 code=1 含模板列表")
        void loadByStrategyId_successWithTemplates() throws Exception {
            AgentConfigLoadVO vo = new AgentConfigLoadVO();
            vo.setId(10L);
            vo.setInitialEngineTemplateId(100L);
            vo.setTemplates(List.of(
                    templateWithBinding(100L, true, "身份核验-首问", 1),
                    templateWithBinding(101L, true, "PTP还款-确认登记", 2),
                    templateWithBinding(102L, false, null, null)
            ));
            when(agentConfigService.loadByStrategyId(10L)).thenReturn(vo);

            mockMvc.perform(get("/api/v1/agent-config/load").param("strategyId", "10"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.id").value(10))
                    .andExpect(jsonPath("$.data.templates.length()").value(3))
                    .andExpect(jsonPath("$.data.templates[0].engineTemplateId").value(100))
                    .andExpect(jsonPath("$.data.templates[0].selected").value(true))
                    .andExpect(jsonPath("$.data.templates[0].tagSource").value(1))
                    .andExpect(jsonPath("$.data.templates[2].selected").value(false));
        }

        @Test
        @DisplayName("TC-A-LOAD-004 按 strategyId 加载 - 策略不存在时返回 code=0")
        void loadByStrategyId_notExist() throws Exception {
            when(agentConfigService.loadByStrategyId(99999L)).thenReturn(null);

            mockMvc.perform(get("/api/v1/agent-config/load").param("strategyId", "99999"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("0"))
                    .andExpect(jsonPath("$.message").value("策略不存在"));
        }
    }

    // ==================== 保存编排配置 ====================

    @Nested
    @DisplayName("保存编排配置")
    class SaveTests {

        @Test
        @DisplayName("TC-A-SAVE-001 保存 - 合法入参返回 code=1 + 回写 strategyId")
        void save_success() throws Exception {
            AgentConfigDTO body = validSaveBody(1L, null);
            AgentConfigDTO saved = new AgentConfigDTO();
            saved.setId(10L);
            saved.setStrategyId(1L);
            saved.setInitialEngineTemplateId(100L);
            when(agentConfigService.save(any(AgentConfigDTO.class))).thenReturn(saved);

            mockMvc.perform(post("/api/v1/agent-config")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(body)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.id").value(10))
                    .andExpect(jsonPath("$.data.strategyId").value(1));
        }

        @Test
        @DisplayName("TC-A-SAVE-002 保存 - 缺少 strategyId 返回 code=100003")
        void save_missingStrategyId() throws Exception {
            String body = "{\"initialEngineTemplateId\":100,\"bindings\":[],\"businessRulePrompt\":\"x\","
                    + "\"taggingPrompt\":\"t\",\"ruleGenPrompt\":\"r\",\"summaryPrompt\":\"s\",\"mockVariable\":\"{}\","
                    + "\"slientStartTime\":\"20:00:00\",\"slientEndTime\":\"08:00:00\",\"promptRoutes\":[]}";

            mockMvc.perform(post("/api/v1/agent-config")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("100003"))
                    .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("strategyId")));
        }

        @Test
        @DisplayName("TC-A-SAVE-003 保存 - strategyId 对应策略不存在返回 code=0")
        void save_strategyNotExist() throws Exception {
            AgentConfigDTO body = validSaveBody(99999L, null);
            when(agentConfigService.save(any(AgentConfigDTO.class)))
                    .thenThrow(new IllegalArgumentException("策略不存在"));

            mockMvc.perform(post("/api/v1/agent-config")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(body)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("0"))
                    .andExpect(jsonPath("$.message").value("策略不存在"));
        }

        @Test
        @DisplayName("TC-A-SAVE-003b 保存 - bindings 为 null 返回 code=0")
        void save_bindingsNull_returnsFail() throws Exception {
            AgentConfigDTO body = validSaveBody(1L, null);
            body.setBindings(null);
            when(agentConfigService.save(any(AgentConfigDTO.class)))
                    .thenThrow(new IllegalArgumentException("bindings不能为null，传空数组[]表示清空绑定"));

            mockMvc.perform(post("/api/v1/agent-config")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(body)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("0"))
                    .andExpect(jsonPath("$.message").value("bindings不能为null，传空数组[]表示清空绑定"));
        }

        @Test
        @DisplayName("TC-A-SAVE-004 更新 - 有 id 时正常更新返回 code=1")
        void save_update_success() throws Exception {
            AgentConfigDTO body = validSaveBody(1L, 10L);
            AgentConfigDTO saved = new AgentConfigDTO();
            saved.setId(10L);
            saved.setStrategyId(1L);
            when(agentConfigService.save(any(AgentConfigDTO.class))).thenReturn(saved);

            mockMvc.perform(post("/api/v1/agent-config")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(body)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.id").value(10));
        }
    }

    // ==================== 生成业务规则 ====================

    @Nested
    @DisplayName("生成业务规则 /api/v1/agent-config/generate-business-rule")
    class GenerateBusinessRuleTests {

        @Test
        @DisplayName("TC-A-RULE-001 正常调用返回 code=1")
        void generateBusinessRule_success() throws Exception {
            when(agentConfigService.generateBusinessRule(any(RuleGenerateDTO.class))).thenReturn("生成的规则内容");

            RuleGenerateDTO dto = buildRuleGenerateDTO();

            mockMvc.perform(post("/api/v1/agent-config/generate-business-rule")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(dto)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data").value("生成的规则内容"));
        }

        @Test
        @DisplayName("TC-A-RULE-002 缺少 ruleGenPrompt 返回 code=100003")
        void generateBusinessRule_missingRuleGenPrompt() throws Exception {
            String body = "{\"bindings\":[{\"tagName\":\"身份核验\",\"engineTemplateId\":100,\"templateName\":\"身份核验模板\",\"templateContent\":\"完整模板内容\",\"tagSource\":1}]}";

            mockMvc.perform(post("/api/v1/agent-config/generate-business-rule")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("100003"));
        }

        @Test
        @DisplayName("TC-A-RULE-003 bindings 为空列表返回 code=100003")
        void generateBusinessRule_emptyBindings() throws Exception {
            String body = "{\"ruleGenPrompt\":\"# Role\\n你是一个 AI Agent 架构师\",\"bindings\":[]}";

            mockMvc.perform(post("/api/v1/agent-config/generate-business-rule")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("100003"));
        }

        @Test
        @DisplayName("TC-A-RULE-004 LLM 异常返回 code=0")
        void generateBusinessRule_llmException() throws Exception {
            when(agentConfigService.generateBusinessRule(any(RuleGenerateDTO.class)))
                    .thenThrow(new IllegalArgumentException("LLM 服务调用失败"));

            RuleGenerateDTO dto = buildRuleGenerateDTO();

            mockMvc.perform(post("/api/v1/agent-config/generate-business-rule")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(dto)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("0"))
                    .andExpect(jsonPath("$.message").value("LLM 服务调用失败"));
        }

        private RuleGenerateDTO buildRuleGenerateDTO() {
            RuleGenerateDTO dto = new RuleGenerateDTO();
            dto.setRuleGenPrompt("# Role\n你是一个 AI Agent 架构师。");

            RuleGenerateDTO.TemplateTagItem item = new RuleGenerateDTO.TemplateTagItem();
            item.setTagName("身份核验-首问");
            item.setEngineTemplateId(100L);
            item.setTemplateName("身份核验模板");
            item.setTemplateContent("尊敬的{customer_name}，请确认您的身份信息...");
            item.setTagSource(TagSourceEnum.MANUAL.getCode());

            dto.setBindings(java.util.List.of(item));
            return dto;
        }
    }

    // ==================== 调试沙箱 ====================

    @Nested
    @DisplayName("调试沙箱 /api/v1/agent-config/debug-sandbox")
    class DebugSandboxTests {

        @Test
        @DisplayName("TC-A-DEBUG-001 正常调用返回 code=1 + 结构化结果")
        void debugSandbox_success() throws Exception {
            LlmDecisionResponse resultVO = new LlmDecisionResponse();
            resultVO.setSelectedTemplateId(100L);
            resultVO.setThought("Mock决策");
            resultVO.setConfidence(0.95);
            when(agentConfigService.debugSandbox(any(SandboxTestDTO.class))).thenReturn(resultVO);

            SandboxTestDTO dto = new SandboxTestDTO();
            dto.setStrategyId(1L);
            dto.setTemplateList(List.of(oneSandboxTemplate()));
            dto.setUserInput("我想了解还款方案");
            dto.setMockVariable("{\"name\":\"test\"}");
            dto.setBusinessRulePrompt("业务规则提示词");

            mockMvc.perform(post("/api/v1/agent-config/debug-sandbox")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(dto)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.selectedTemplateId").value(100))
                    .andExpect(jsonPath("$.data.thought").isNotEmpty());
            verify(agentConfigService).debugSandbox(any(SandboxTestDTO.class));
        }

        @Test
        @DisplayName("TC-A-DEBUG-002 不传 userInput 和 mockVariable 仍正常返回 code=1")
        void debugSandbox_withoutOptionalParams() throws Exception {
            LlmDecisionResponse resultVO = new LlmDecisionResponse();
            resultVO.setSelectedTemplateId(100L);
            resultVO.setThought("{}");
            when(agentConfigService.debugSandbox(any(SandboxTestDTO.class))).thenReturn(resultVO);

            SandboxTestDTO dto = new SandboxTestDTO();
            dto.setStrategyId(1L);
            dto.setTemplateList(List.of(oneSandboxTemplate()));
            dto.setBusinessRulePrompt("业务规则");

            mockMvc.perform(post("/api/v1/agent-config/debug-sandbox")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(dto)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"));
        }

        @Test
        @DisplayName("TC-A-DEBUG-003 route_mode=1 时未传 llm_merchant_id 返回 code=0")
        void debugSandbox_missingLlmMerchantId() throws Exception {
            String body = "{\"strategyId\":1,\"routeMode\":1,\"businessRulePrompt\":\"规则\","
                    + "\"userInput\":\"测试\",\"templateList\":[{\"engineTemplateId\":100,\"keyName\":\"k\",\"body\":\"b\"}]}";
            doThrow(new IllegalArgumentException("调试沙箱接口：route_mode=1（AI引擎）时 llm_merchant_id 必填"))
                    .when(agentConfigService).debugSandbox(argThat(dto ->
                            LlmRouteModeEnum.requiresLlmMerchantId(dto.getRouteMode())
                                    && (dto.getLlmMerchantId() == null || dto.getLlmMerchantId().isEmpty())));

            mockMvc.perform(post("/api/v1/agent-config/debug-sandbox")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("0"))
                    .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("llm_merchant_id 必填")));
        }

        @Test
        @DisplayName("TC-A-DEBUG-003b 缺少 businessRulePrompt 返回 code=100003")
        void debugSandbox_missingBusinessRulePrompt() throws Exception {
            String body = "{\"strategyId\":1}";

            mockMvc.perform(post("/api/v1/agent-config/debug-sandbox")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("100003"))
                    .andExpect(jsonPath("$.message").value("业务规则提示词必填"));
        }

        @Test
        @DisplayName("TC-A-DEBUG-004 策略不存在返回 code=0")
        void debugSandbox_configNotExist() throws Exception {
            when(agentConfigService.debugSandbox(any(SandboxTestDTO.class)))
                    .thenThrow(new IllegalArgumentException("策略不存在"));

            SandboxTestDTO dto = new SandboxTestDTO();
            dto.setStrategyId(99999L);
            dto.setUserInput("测试");
            dto.setBusinessRulePrompt("规则");

            mockMvc.perform(post("/api/v1/agent-config/debug-sandbox")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(dto)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("0"))
                    .andExpect(jsonPath("$.message").value("策略不存在"));
        }

        @Test
        @DisplayName("TC-A-DEBUG-005 strategyId=31 流程：路由 AI 引擎 202502200、68 模板、默认 businessRulePrompt、用户输入「我明天就还200」上送沙箱返回 code=1")
        void debugSandbox_strategy31_flow() throws Exception {
            LlmDecisionResponse resultVO = new LlmDecisionResponse();
            resultVO.setSelectedTemplateId(36L);
            resultVO.setThought("用户承诺明天还200元，属于PTP场景，使用【PTP确认-登记】模板36。");
            when(agentConfigService.debugSandbox(any(SandboxTestDTO.class))).thenReturn(resultVO);

            String body;
            try (InputStream in = getClass().getResourceAsStream("/strategy31-debug-sandbox-request.json")) {
                body = in != null ? new String(in.readAllBytes(), StandardCharsets.UTF_8) : "{}";
            }
            mockMvc.perform(post("/api/v1/agent-config/debug-sandbox")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.selectedTemplateId").value(36))
                    .andExpect(jsonPath("$.data.thought").isNotEmpty());
            verify(agentConfigService).debugSandbox(argThat(dto ->
                    Long.valueOf(31).equals(dto.getStrategyId())
                            && "202502200".equals(dto.getLlmMerchantId())
                            && "我明天就还200".equals(dto.getUserInput())
                            && dto.getMockVariable() != null
                            && dto.getMockVariable().contains("张三")
                            && dto.getMockVariable().contains("company")));
        }
    }

    // ==================== 辅助方法 ====================

    private static TemplateWithBindingVO templateWithBinding(Long engineTemplateId, boolean selected, String tagName, Integer tagSource) {
        TemplateWithBindingVO t = new TemplateWithBindingVO();
        t.setEngineTemplateId(engineTemplateId);
        t.setSelected(selected);
        t.setTagName(tagName);
        t.setTagSource(tagSource);
        return t;
    }

    private static SandboxTestDTO.SandboxTemplateItem oneSandboxTemplate() {
        SandboxTestDTO.SandboxTemplateItem t = new SandboxTestDTO.SandboxTemplateItem();
        t.setEngineTemplateId(100L);
        t.setKeyName("KEY");
        t.setBody("body");
        return t;
    }

    private static AgentConfigDTO validSaveBody(Long strategyId, Long configId) {
        AgentConfigDTO dto = new AgentConfigDTO();
        dto.setStrategyId(strategyId);
        dto.setInitialEngineTemplateId(100L);
        dto.setBindings(Collections.emptyList());
        dto.setBusinessRulePrompt("业务规则");
        dto.setTaggingPrompt("打标词");
        dto.setRuleGenPrompt("规则词");
        dto.setSummaryPrompt("总结词");
        dto.setMockVariable("{}");
        dto.setSlientStartTime("20:00:00");
        dto.setSlientEndTime("08:00:00");
        if (configId != null) {
            dto.setId(configId);
        }
        return dto;
    }
}

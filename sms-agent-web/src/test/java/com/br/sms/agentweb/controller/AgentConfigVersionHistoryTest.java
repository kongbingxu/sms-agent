package com.br.sms.agentweb.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.br.sms.agentcommon.common.enums.EffectiveStatusEnum;
import com.br.sms.agentcommon.entity.SmsAgentConfig;
import com.br.sms.agentcommon.entity.SmsAgentConfigSnapshot;
import com.br.sms.agentcommon.entity.SmsApiCodeConfig;
import com.br.sms.agentcommon.entity.SmsStrategy;
import com.br.sms.agentcommon.entity.SmsTemplate;
import com.br.sms.agentcommon.mapper.SmsAgentConfigMapper;
import com.br.sms.agentcommon.mapper.SmsAgentConfigSnapshotMapper;
import com.br.sms.agentcommon.mapper.SmsAgentPromptRouteMapper;
import com.br.sms.agentcommon.mapper.SmsApiCodeConfigMapper;
import com.br.sms.agentcommon.mapper.SmsStrategyMapper;
import com.br.sms.agentcommon.mapper.SmsTemplateMapper;
import com.br.sms.agentcommon.mapper.SmsTemplateTagBindingMapper;
import com.alibaba.fastjson.JSON;
import com.br.sms.agentcommon.dto.SmsAgentUserDetail;
import com.br.sms.agentcommon.entity.SmsAgentPromptRoute;
import com.br.sms.agentweb.dto.AgentConfigDTO;
import com.br.sms.agentweb.util.RedisAuthService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Agent 编排版本历史（快照）与模型配置（promptRoutes）集成测试。
 * 验收：保存编排后 sms_agent_config_snapshot 新增快照且含 promptRoutes；同 agent_config_id 下仅最新一条 is_effective=1；加载返回 promptRoutes。
 * 依赖：真实 DB，库表需与 .cursor/docs/数据库设计.md 一致（含 sms_agent_config_snapshot、sms_agent_prompt_route、sms_strategy.is_effective）。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
class AgentConfigVersionHistoryTest {

    /** 每用例唯一，避免本地重复跑集成测试时 api_code 唯一索引冲突 */
    private String e2eApiCode;
    /** 与 SessionInterceptor 中 AUTH_SESSION 类型一致 */
    private static final String AUTH_SESSION_TYPE = "AUTH_SESSION";
    private static final String E2E_SESSION_ID = "e2e-version-history-session";
    private static final String E2E_AUDIT_USER = "e2e_version_history_operator";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RedisAuthService redisAuthService;

    @Autowired
    private SmsApiCodeConfigMapper apiCodeConfigMapper;

    @Autowired
    private SmsTemplateMapper templateMapper;

    @Autowired
    private SmsStrategyMapper strategyMapper;

    @Autowired
    private SmsAgentConfigMapper agentConfigMapper;

    @Autowired
    private SmsTemplateTagBindingMapper templateTagBindingMapper;

    @Autowired
    private SmsAgentConfigSnapshotMapper agentConfigSnapshotMapper;

    @Autowired
    private SmsAgentPromptRouteMapper promptRouteMapper;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private Long seededTemplateId;
    private Long createdStrategyId;
    private Long createdAgentConfigId;

    @BeforeEach
    void seedData() {
        e2eApiCode = "E2E_SNAPSHOT_" + System.nanoTime();
        SmsApiCodeConfig merchant = new SmsApiCodeConfig();
        merchant.setApiCode(e2eApiCode);
        merchant.setMerchantName("E2E快照商户_" + System.nanoTime());
        merchant.setIsDelete(0);
        merchant.setCreateTime(LocalDateTime.now());
        merchant.setUpdateTime(LocalDateTime.now());
        // 先注释下
//        apiCodeConfigMapper.insert(merchant);

        SmsTemplate template = new SmsTemplate();
        template.setApiCode(e2eApiCode);
        template.setKeyName("E2E_SNAPSHOT_TEMPLATE");
        template.setBody("快照测试模板内容");
        template.setIsDelete(0);
        template.setCreateTime(LocalDateTime.now());
        template.setUpdateTime(LocalDateTime.now());
        templateMapper.insert(template);
        seededTemplateId = template.getId();

        SmsStrategy strategy = new SmsStrategy();
        strategy.setApiCode(e2eApiCode);
        strategy.setStrategyCode("SNAPSHOT_STR_" + System.currentTimeMillis());
        strategy.setStrategyName("E2E快照策略");
        strategy.setUserType("E2E");
        strategy.setAgentConfigId(null);
        strategy.setIsDelete(0);
        strategy.setCreateTime(LocalDateTime.now());
        strategy.setUpdateTime(LocalDateTime.now());
        strategyMapper.insert(strategy);
        createdStrategyId = strategy.getId();

        SmsAgentUserDetail loginUser = new SmsAgentUserDetail();
        loginUser.setUserName(E2E_AUDIT_USER);
        when(redisAuthService.get(eq(E2E_SESSION_ID), eq(AUTH_SESSION_TYPE))).thenReturn(JSON.toJSONString(loginUser));
        when(redisAuthService.expire(eq(E2E_SESSION_ID), eq(AUTH_SESSION_TYPE), anyInt())).thenReturn(true);
    }

    private static MockHttpServletRequestBuilder withTestSession(MockHttpServletRequestBuilder builder) {
        return builder.header("sessionId", E2E_SESSION_ID);
    }

    @AfterEach
    void cleanup() {
        if (createdAgentConfigId != null) {
            List<SmsAgentConfigSnapshot> snapshots = agentConfigSnapshotMapper.selectList(
                    new LambdaQueryWrapper<SmsAgentConfigSnapshot>()
                            .eq(SmsAgentConfigSnapshot::getAgentConfigId, createdAgentConfigId));
            for (SmsAgentConfigSnapshot s : snapshots) {
                s.setIsDelete(1);
                s.setUpdateTime(LocalDateTime.now());
                agentConfigSnapshotMapper.updateById(s);
            }
            List<SmsAgentPromptRoute> routes = promptRouteMapper.selectList(
                    new LambdaQueryWrapper<SmsAgentPromptRoute>()
                            .eq(SmsAgentPromptRoute::getAgentConfigId, createdAgentConfigId));
            for (SmsAgentPromptRoute r : routes) {
                r.setIsDelete(1);
                r.setUpdateTime(LocalDateTime.now());
                promptRouteMapper.updateById(r);
            }
            templateTagBindingMapper.physicalDeleteByAgentConfigId(createdAgentConfigId);
            SmsAgentConfig ac = agentConfigMapper.selectById(createdAgentConfigId);
            if (ac != null) {
                ac.setIsDelete(1);
                ac.setUpdateTime(LocalDateTime.now());
                agentConfigMapper.updateById(ac);
            }
        }
        if (createdStrategyId != null) {
            SmsStrategy s = strategyMapper.selectById(createdStrategyId);
            if (s != null) {
                s.setIsDelete(1);
                s.setUpdateTime(LocalDateTime.now());
                strategyMapper.updateById(s);
            }
        }
    }

    @Test
    @DisplayName("首次保存编排后落快照：1 条快照，version_no=1，is_effective=1，审计字段为当前登录 userName")
    void firstSave_createsSnapshot() throws Exception {
        AgentConfigDTO saveDTO = buildSaveDTO(createdStrategyId, null, "打标词1", "规则词1");
        ResultActions res = mockMvc.perform(withTestSession(post("/api/v1/agent-config"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(saveDTO)));
        res.andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1"))
                .andExpect(jsonPath("$.data.id").isNumber());
        createdAgentConfigId = objectMapper.readTree(res.andReturn().getResponse().getContentAsString())
                .path("data").path("id").asLong();

        List<SmsAgentConfigSnapshot> list = agentConfigSnapshotMapper.selectList(
                new LambdaQueryWrapper<SmsAgentConfigSnapshot>()
                        .eq(SmsAgentConfigSnapshot::getAgentConfigId, createdAgentConfigId));
        assertThat(list).hasSize(1);
        SmsAgentConfigSnapshot snap = list.get(0);
        assertThat(snap.getVersionNo()).isEqualTo(1);
        assertThat(snap.getIsEffective()).isEqualTo(EffectiveStatusEnum.ACTIVE.getCode());
        assertThat(snap.getCreateEn()).isEqualTo(E2E_AUDIT_USER);
        assertThat(snap.getUpdateEn()).isEqualTo(E2E_AUDIT_USER);
        assertThat(snap.getSnapshot()).isNotBlank();
        JsonNode root = objectMapper.readTree(snap.getSnapshot());
        assertThat(root.has("agentConfig")).isTrue();
        assertThat(root.has("templateTagBindings")).isTrue();
        assertThat(root.has("promptRoutes")).isTrue();
    }

    @Test
    @DisplayName("同一编排再次保存：version_no 递增，仅最新一条 is_effective=1")
    void secondSave_incrementsVersionAndOnlyLatestEffective() throws Exception {
        AgentConfigDTO firstDTO = buildSaveDTO(createdStrategyId, null, "打标词1", "规则词1");
        ResultActions firstRes = mockMvc.perform(withTestSession(post("/api/v1/agent-config"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(firstDTO)));
        firstRes.andExpect(status().isOk()).andExpect(jsonPath("$.code").value("1"));
        createdAgentConfigId = objectMapper.readTree(firstRes.andReturn().getResponse().getContentAsString())
                .path("data").path("id").asLong();

        AgentConfigDTO secondDTO = buildSaveDTO(createdStrategyId, createdAgentConfigId, "打标词2", "规则词2");
        mockMvc.perform(withTestSession(post("/api/v1/agent-config"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(secondDTO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1"));

        List<SmsAgentConfigSnapshot> list = agentConfigSnapshotMapper.selectList(
                new LambdaQueryWrapper<SmsAgentConfigSnapshot>()
                        .eq(SmsAgentConfigSnapshot::getAgentConfigId, createdAgentConfigId)
                        .orderByAsc(SmsAgentConfigSnapshot::getVersionNo));
        assertThat(list).hasSize(2);
        assertThat(list.get(0).getVersionNo()).isEqualTo(1);
        assertThat(list.get(0).getIsEffective()).isEqualTo(EffectiveStatusEnum.INACTIVE.getCode());
        assertThat(list.get(1).getVersionNo()).isEqualTo(2);
        assertThat(list.get(1).getIsEffective()).isEqualTo(EffectiveStatusEnum.ACTIVE.getCode());
        assertThat(list.get(1).getCreateEn()).isEqualTo(E2E_AUDIT_USER);
        assertThat(list.get(1).getUpdateEn()).isEqualTo(E2E_AUDIT_USER);
    }

    @Test
    @DisplayName("快照 JSON 结构：含 agentConfig、promptRoutes（根节点）、templateTagBindings")
    void snapshotJsonStructure() throws Exception {
        AgentConfigDTO saveDTO = buildSaveDTO(createdStrategyId, null, "打标词", "规则词");
        saveDTO.setBindings(List.of(
                bindingItem(seededTemplateId, "身份核验-首问", 1)
        ));
        ResultActions res = mockMvc.perform(withTestSession(post("/api/v1/agent-config"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(saveDTO)));
        res.andExpect(status().isOk()).andExpect(jsonPath("$.code").value("1"));
        createdAgentConfigId = objectMapper.readTree(res.andReturn().getResponse().getContentAsString())
                .path("data").path("id").asLong();

        List<SmsAgentConfigSnapshot> list = agentConfigSnapshotMapper.selectList(
                new LambdaQueryWrapper<SmsAgentConfigSnapshot>()
                        .eq(SmsAgentConfigSnapshot::getAgentConfigId, createdAgentConfigId));
        assertThat(list).hasSize(1);
        JsonNode root = objectMapper.readTree(list.get(0).getSnapshot());
        JsonNode agentConfig = root.get("agentConfig");
        assertThat(agentConfig).isNotNull();
        assertThat(agentConfig.has("id")).isTrue();
        assertThat(agentConfig.has("initialEngineTemplateId")).isTrue();
        assertThat(agentConfig.has("taggingPrompt")).isTrue();
        assertThat(agentConfig.has("ruleGenPrompt")).isTrue();
        assertThat(agentConfig.has("businessRulePrompt")).isTrue();
        assertThat(agentConfig.has("summaryPrompt")).isTrue();
        assertThat(agentConfig.has("mockVariable")).isTrue();
        assertThat(agentConfig.has("extend")).isTrue();

        assertThat(root.has("promptRoutes")).isTrue();
        JsonNode promptRoutes = root.get("promptRoutes");
        assertThat(promptRoutes.isArray()).isTrue();
        assertThat(promptRoutes.size()).isEqualTo(4);
        JsonNode firstRoute = promptRoutes.get(0);
        assertThat(firstRoute.has("promptType")).isTrue();
        assertThat(firstRoute.has("routeMode")).isTrue();
        assertThat(firstRoute.has("llmMerchantId")).isTrue();
        assertThat(firstRoute.has("llmMerchantName")).isTrue();
        assertThat(firstRoute.has("cybotToken")).isTrue();
        assertThat(firstRoute.has("cybotRobotId")).isTrue();
        assertThat(firstRoute.has("cybotUserName")).isTrue();

        JsonNode bindings = root.get("templateTagBindings");
        assertThat(bindings).isNotNull();
        assertThat(bindings.isArray()).isTrue();
        assertThat(bindings.size()).isEqualTo(1);
        JsonNode item = bindings.get(0);
        assertThat(item.has("engineTemplateId")).isTrue();
        assertThat(item.has("tagName")).isTrue();
        assertThat(item.has("tagSource")).isTrue();
    }

    @Test
    @DisplayName("保存带 promptRoutes：落库后加载返回一致，快照含 promptRoutes")
    void saveWithPromptRoutes_persistsAndSnapshotContainsPromptRoutes() throws Exception {
        AgentConfigDTO saveDTO = buildSaveDTO(createdStrategyId, null, "打标词", "规则词");
        ResultActions res = mockMvc.perform(withTestSession(post("/api/v1/agent-config"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(saveDTO)));
        res.andExpect(status().isOk()).andExpect(jsonPath("$.code").value("1"));
        createdAgentConfigId = objectMapper.readTree(res.andReturn().getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(withTestSession(get("/api/v1/agent-config/load").param("strategyId", String.valueOf(createdStrategyId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("1"))
                .andExpect(jsonPath("$.data.promptRoutes").isArray())
                .andExpect(jsonPath("$.data.promptRoutes.length()").value(4));

        List<SmsAgentConfigSnapshot> list = agentConfigSnapshotMapper.selectList(
                new LambdaQueryWrapper<SmsAgentConfigSnapshot>()
                        .eq(SmsAgentConfigSnapshot::getAgentConfigId, createdAgentConfigId));
        assertThat(list).hasSize(1);
        JsonNode root = objectMapper.readTree(list.get(0).getSnapshot());
        assertThat(root.get("promptRoutes").size()).isEqualTo(4);
        List<String> types = new ArrayList<>();
        root.get("promptRoutes").forEach(n -> types.add(n.get("promptType").asText()));
        assertThat(types).containsExactlyInAnyOrder("DECISION", "TAGGING", "RULE_GEN", "SUMMARY");
    }

    private static List<AgentConfigDTO.PromptRouteItem> defaultFourPromptRoutes() {
        String model = "gemini-3-flash-preview";
        return List.of(
                promptRouteItem("DECISION", 1, model, null, null, null),
                promptRouteItem("TAGGING", 1, model, null, null, null),
                promptRouteItem("RULE_GEN", 1, model, null, null, null),
                promptRouteItem("SUMMARY", 1, model, null, null, null)
        );
    }

    private static AgentConfigDTO.PromptRouteItem promptRouteItem(String promptType, int routeMode,
                                                                   String llmMerchantId, String cybotToken,
                                                                   String cybotRobotId, String cybotUserName) {
        AgentConfigDTO.PromptRouteItem item = new AgentConfigDTO.PromptRouteItem();
        item.setPromptType(promptType);
        item.setRouteMode(routeMode);
        item.setLlmMerchantId(llmMerchantId);
        item.setLlmMerchantName(llmMerchantId);
        item.setCybotToken(cybotToken);
        item.setCybotRobotId(cybotRobotId);
        item.setCybotUserName(cybotUserName);
        return item;
    }

    private AgentConfigDTO buildSaveDTO(Long strategyId, Long configId, String taggingPrompt, String ruleGenPrompt) {
        AgentConfigDTO dto = new AgentConfigDTO();
        dto.setStrategyId(strategyId);
        dto.setInitialEngineTemplateId(seededTemplateId);
        dto.setTaggingPrompt(taggingPrompt);
        dto.setRuleGenPrompt(ruleGenPrompt);
        dto.setBusinessRulePrompt("业务规则");
        dto.setSummaryPrompt("总结词");
        dto.setMockVariable("{}");
        dto.setBindings(List.of(bindingItem(seededTemplateId, "身份核验-首问", 1)));
        dto.setPromptRoutes(defaultFourPromptRoutes());
        dto.setSlientStartTime("20:00:00");
        dto.setSlientEndTime("08:00:00");
        if (configId != null) {
            dto.setId(configId);
        }
        return dto;
    }

    private static AgentConfigDTO.BindingItem bindingItem(Long engineTemplateId, String tagName, int tagSource) {
        AgentConfigDTO.BindingItem item = new AgentConfigDTO.BindingItem();
        item.setEngineTemplateId(engineTemplateId);
        item.setTagName(tagName);
        item.setTagSource(tagSource);
        return item;
    }
}

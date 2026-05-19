package com.br.sms.agentweb.controller;

import com.br.sms.agentcommon.common.PageResult;
import com.br.sms.agentweb.dto.MerchantVO;
import com.br.sms.agentweb.dto.StrategyCreateDTO;
import com.br.sms.agentweb.dto.StrategyVO;
import com.br.sms.agentweb.service.MerchantService;
import com.br.sms.agentweb.service.StrategyService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 策略配置功能 Controller 测试（含商户接口、策略列表、策略编号、源策略、创建策略、策略详情）
 */
@org.springframework.boot.test.context.SpringBootTest(
        webEnvironment = org.springframework.boot.test.context.SpringBootTest.WebEnvironment.MOCK,
        classes = {
                StrategyController.class,
                com.br.sms.agentweb.config.GlobalExceptionHandler.class,
                org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration.class,
                org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration.class,
                org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration.class
        }
)
@AutoConfigureMockMvc
class StrategyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @MockitoBean
    private StrategyService strategyService;

    @MockitoBean
    private MerchantService merchantService;

    // ==================== 商户接口 ====================

    @Nested
    @DisplayName("商户接口 /api/v1/strategies/merchants")
    class MerchantTests {

        @Test
        @DisplayName("TC-M-001 查询商户列表 - 正常返回 code=1 及列表")
        void list_success() throws Exception {
            MerchantVO m1 = new MerchantVO();
            m1.setId(1L);
            m1.setApiCode("3700001");
            m1.setMerchantName("测试商户A");
            when(merchantService.list(any())).thenReturn(List.of(m1));

            mockMvc.perform(get("/api/v1/strategies/merchants"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].apiCode").value("3700001"))
                    .andExpect(jsonPath("$.data[0].merchantName").value("测试商户A"));
            verify(merchantService).list(any());
        }

        @Test
        @DisplayName("TC-M-002 查询商户列表 - 空数据返回 code=1, data=[]")
        void list_empty() throws Exception {
            when(merchantService.list(any())).thenReturn(Collections.emptyList());

            mockMvc.perform(get("/api/v1/strategies/merchants"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.length()").value(0));
        }
    }

    // ==================== 策略列表 ====================

    @Nested
    @DisplayName("策略列表 /api/v1/strategies")
    class StrategyListTests {

        @Test
        @DisplayName("TC-L-001 默认查询 - 无参数返回分页结果 code=1")
        void list_default() throws Exception {
            PageResult<StrategyVO> page = new PageResult<>(List.of(buildVO(1L)), 1L, 1L, 10L);
            when(strategyService.list(any())).thenReturn(page);

            mockMvc.perform(get("/api/v1/strategies"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.records.length()").value(1))
                    .andExpect(jsonPath("$.data.total").value(1))
                    .andExpect(jsonPath("$.data.current").value(1))
                    .andExpect(jsonPath("$.data.size").value(10));
        }

        @Test
        @DisplayName("TC-L-002 按 apiCode 筛选返回匹配记录")
        void list_filterByApiCode() throws Exception {
            PageResult<StrategyVO> page = new PageResult<>(List.of(buildVO(1L)), 1L, 1L, 10L);
            when(strategyService.list(any())).thenReturn(page);

            mockMvc.perform(get("/api/v1/strategies").param("apiCode", "3700001"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.records.length()").value(1));
        }

        @Test
        @DisplayName("TC-L-003 keyword 模糊查询命中策略")
        void list_keywordMatch() throws Exception {
            StrategyVO vo = buildVO(1L);
            vo.setStrategyName("M1-高风险策略");
            PageResult<StrategyVO> page = new PageResult<>(List.of(vo), 1L, 1L, 10L);
            when(strategyService.list(any())).thenReturn(page);

            mockMvc.perform(get("/api/v1/strategies").param("keyword", "M1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.records[0].strategyName").value("M1-高风险策略"));
        }

        @Test
        @DisplayName("TC-L-004 keyword 无匹配返回空列表")
        void list_keywordNoMatch() throws Exception {
            PageResult<StrategyVO> page = new PageResult<>(Collections.emptyList(), 0L, 1L, 10L);
            when(strategyService.list(any())).thenReturn(page);

            mockMvc.perform(get("/api/v1/strategies").param("keyword", "NOTEXIST999"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.records.length()").value(0))
                    .andExpect(jsonPath("$.data.total").value(0));
        }

        @Test
        @DisplayName("TC-L-005 分页参数 current=2, size=5")
        void list_pagination() throws Exception {
            PageResult<StrategyVO> page = new PageResult<>(List.of(buildVO(6L)), 11L, 2L, 5L);
            when(strategyService.list(any())).thenReturn(page);

            mockMvc.perform(get("/api/v1/strategies")
                            .param("current", "2")
                            .param("size", "5"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.current").value(2))
                    .andExpect(jsonPath("$.data.size").value(5))
                    .andExpect(jsonPath("$.data.total").value(11));
        }

        @Test
        @DisplayName("TC-L-006 列表返回分页结果（仅含未删除策略 is_delete=0）")
        void list_returnsOnlyUndeleted() throws Exception {
            StrategyVO v1 = buildVO(1L);
            StrategyVO v2 = buildVO(2L);
            v2.setStrategyName("策略2");
            PageResult<StrategyVO> page = new PageResult<>(List.of(v1, v2), 2L, 1L, 10L);
            when(strategyService.list(any())).thenReturn(page);

            mockMvc.perform(get("/api/v1/strategies"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.records.length()").value(2));
        }

        @Test
        @DisplayName("TC-L-007 列表记录包含商户名称字段")
        void list_containsMerchantName() throws Exception {
            StrategyVO vo = buildVO(1L);
            vo.setMerchantName("商户A");
            PageResult<StrategyVO> page = new PageResult<>(List.of(vo), 1L, 1L, 10L);
            when(strategyService.list(any())).thenReturn(page);

            mockMvc.perform(get("/api/v1/strategies"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.records[0].merchantName").value("商户A"));
        }
    }

    // ==================== 生成策略编号 ====================

    @Nested
    @DisplayName("生成策略编号 /api/v1/strategies/strategy-code")
    class GenerateCodeTests {

        @Test
        @DisplayName("TC-G-001 生成策略编号返回 code=1 且格式正确")
        void generateCode_success() throws Exception {
            when(strategyService.generateStrategyCode()).thenReturn("SmsStrategy202602254333");

            mockMvc.perform(get("/api/v1/strategies/strategy-code"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data").value("SmsStrategy202602254333"));
            verify(strategyService).generateStrategyCode();
        }
    }

    // ==================== 源策略选项 ====================

    @Nested
    @DisplayName("源策略选项 /api/v1/strategies/source-options")
    class SourceOptionsTests {

        @Test
        @DisplayName("TC-S-001 查询源策略 - 传 apiCode 返回 is_effective=1 的有效策略")
        void sourceOptions_success() throws Exception {
            StrategyVO vo = buildVO(1L);
            when(strategyService.listSourceOptions("3700001")).thenReturn(List.of(vo));

            mockMvc.perform(get("/api/v1/strategies/source-options").param("apiCode", "3700001"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.length()").value(1));
            verify(strategyService).listSourceOptions("3700001");
        }

        @Test
        @DisplayName("TC-S-002 查询源策略 - 缺少 apiCode 返回 400/参数错误")
        void sourceOptions_missingApiCode() throws Exception {
            mockMvc.perform(get("/api/v1/strategies/source-options"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("100003"))
                    .andExpect(jsonPath("$.message").value("apiCode不能为空"));
        }

        @Test
        @DisplayName("TC-S-003 查询源策略 - 无匹配返回空列表")
        void sourceOptions_empty() throws Exception {
            when(strategyService.listSourceOptions("9999999")).thenReturn(Collections.emptyList());

            mockMvc.perform(get("/api/v1/strategies/source-options").param("apiCode", "9999999"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.length()").value(0));
        }
    }

    // ==================== 创建策略 ====================

    @Nested
    @DisplayName("创建策略 POST /api/v1/strategies")
    class CreateStrategyTests {

        @Test
        @DisplayName("TC-C-001 创建空白策略 - 正常返回 code=1, agentConfigId=null")
        void createBlank_success() throws Exception {
            StrategyVO result = buildVO(10L);
            result.setAgentConfigId(null);
            when(strategyService.create(any(StrategyCreateDTO.class))).thenReturn(result);

            String body = objectMapper.writeValueAsString(blankCreateDTO());
            mockMvc.perform(post("/api/v1/strategies")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.id").value(10))
                    .andExpect(jsonPath("$.data.agentConfigId").isEmpty());
        }

        @Test
        @DisplayName("TC-C-002 复制已有策略 - 正常返回 code=1, agentConfigId 不为空")
        void createCopy_success() throws Exception {
            StrategyVO result = buildVO(11L);
            result.setAgentConfigId(20L);
            when(strategyService.create(any(StrategyCreateDTO.class))).thenReturn(result);

            StrategyCreateDTO dto = blankCreateDTO();
            dto.setSourceStrategyId(1L);
            String body = objectMapper.writeValueAsString(dto);

            mockMvc.perform(post("/api/v1/strategies")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.id").value(11))
                    .andExpect(jsonPath("$.data.agentConfigId").value(20));
        }

        @Test
        @DisplayName("TC-C-003 缺少 strategyCode 返回 code=100003")
        void create_missingStrategyCode() throws Exception {
            String body = "{\"apiCode\":\"3700001\",\"strategyName\":\"test\",\"userType\":\"M1\"}";

            mockMvc.perform(post("/api/v1/strategies")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("100003"));
        }

        @Test
        @DisplayName("TC-C-004 缺少 apiCode 返回 code=100003")
        void create_missingApiCode() throws Exception {
            String body = "{\"strategyCode\":\"SmsStrategy20260225820\",\"strategyName\":\"test\",\"userType\":\"M1\"}";

            mockMvc.perform(post("/api/v1/strategies")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("100003"));
        }

        @Test
        @DisplayName("TC-C-005 缺少 strategyName 返回 code=100003")
        void create_missingStrategyName() throws Exception {
            String body = "{\"strategyCode\":\"SmsStrategy20260225820\",\"apiCode\":\"3700001\",\"userType\":\"M1\"}";

            mockMvc.perform(post("/api/v1/strategies")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("100003"));
        }

        @Test
        @DisplayName("TC-C-006 缺少 userType 返回 code=100003")
        void create_missingUserType() throws Exception {
            String body = "{\"strategyCode\":\"SmsStrategy20260225820\",\"apiCode\":\"3700001\",\"strategyName\":\"test\"}";

            mockMvc.perform(post("/api/v1/strategies")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("100003"));
        }

        @Test
        @DisplayName("TC-C-007 复制策略 - 源策略不存在返回 code=0")
        void createCopy_sourceNotExist() throws Exception {
            when(strategyService.create(any(StrategyCreateDTO.class)))
                    .thenThrow(new IllegalArgumentException("源策略不存在或已删除"));

            StrategyCreateDTO dto = blankCreateDTO();
            dto.setSourceStrategyId(99999L);
            String body = objectMapper.writeValueAsString(dto);

            mockMvc.perform(post("/api/v1/strategies")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("0"))
                    .andExpect(jsonPath("$.message").value("源策略不存在或已删除"));
        }

        @Test
        @DisplayName("TC-C-008 复制策略 - 源策略商户不匹配返回失败")
        void createCopy_apiCodeMismatch() throws Exception {
            when(strategyService.create(any(StrategyCreateDTO.class)))
                    .thenThrow(new IllegalArgumentException("源策略商户与当前选择商户不一致"));

            StrategyCreateDTO dto = blankCreateDTO();
            dto.setSourceStrategyId(1L);
            dto.setApiCode("DIFFERENT_API");
            String body = objectMapper.writeValueAsString(dto);

            mockMvc.perform(post("/api/v1/strategies")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("0"));
        }

        @Test
        @DisplayName("TC-C-009 复制策略 - 源策略无 Agent 编排返回失败")
        void createCopy_sourceNoAgentConfig() throws Exception {
            when(strategyService.create(any(StrategyCreateDTO.class)))
                    .thenThrow(new IllegalArgumentException("源策略未配置Agent编排，无法复制"));

            StrategyCreateDTO dto = blankCreateDTO();
            dto.setSourceStrategyId(1L);
            String body = objectMapper.writeValueAsString(dto);

            mockMvc.perform(post("/api/v1/strategies")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("0"));
        }

        @Test
        @DisplayName("TC-C-010 复制策略 - 源策略非有效（is_effective=0）返回失败")
        void createCopy_sourceNotEffective() throws Exception {
            when(strategyService.create(any(StrategyCreateDTO.class)))
                    .thenThrow(new IllegalArgumentException("源策略非有效状态，仅可复制有效策略"));

            StrategyCreateDTO dto = blankCreateDTO();
            dto.setSourceStrategyId(1L);
            String body = objectMapper.writeValueAsString(dto);

            mockMvc.perform(post("/api/v1/strategies")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("0"))
                    .andExpect(jsonPath("$.message").value("源策略非有效状态，仅可复制有效策略"));
        }

        @Test
        @DisplayName("TC-C-011 空 body 返回 code=100003")
        void create_emptyBody() throws Exception {
            mockMvc.perform(post("/api/v1/strategies")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("100003"));
        }
    }

    // ==================== 策略详情 ====================

    @Nested
    @DisplayName("策略详情 /api/v1/strategies/{strategyCode}")
    class StrategyDetailTests {

        @Test
        @DisplayName("TC-D-001 查询详情 - 存在时返回 code=1")
        void detail_success() throws Exception {
            StrategyVO vo = buildVO(1L);
            vo.setStrategyCode("SmsStrategy202602254333");
            when(strategyService.getByStrategyCode("SmsStrategy202602254333")).thenReturn(vo);

            mockMvc.perform(get("/api/v1/strategies/SmsStrategy202602254333"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("1"))
                    .andExpect(jsonPath("$.data.strategyCode").value("SmsStrategy202602254333"));
        }

        @Test
        @DisplayName("TC-D-002 查询详情 - 不存在时返回 code=0")
        void detail_notExist() throws Exception {
            when(strategyService.getByStrategyCode("NOTEXIST")).thenReturn(null);

            mockMvc.perform(get("/api/v1/strategies/NOTEXIST"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value("0"))
                    .andExpect(jsonPath("$.message").value("策略不存在"));
        }
    }

    // ==================== 辅助方法 ====================

    private static StrategyVO buildVO(Long id) {
        StrategyVO vo = new StrategyVO();
        vo.setId(id);
        vo.setApiCode("3700001");
        vo.setStrategyCode("SmsStrategy202602254333");
        vo.setStrategyName("测试策略");
        vo.setUserType("M1逾期");
        vo.setCreateTime(LocalDateTime.of(2026, 2, 25, 10, 0));
        vo.setUpdateTime(LocalDateTime.of(2026, 2, 25, 10, 0));
        return vo;
    }

    private static StrategyCreateDTO blankCreateDTO() {
        StrategyCreateDTO dto = new StrategyCreateDTO();
        dto.setStrategyCode("SmsStrategy20260225820");
        dto.setApiCode("3700001");
        dto.setStrategyName("M1-测试策略");
        dto.setUserType("M1 逾期高风险");
        return dto;
    }
}

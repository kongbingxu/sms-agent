package com.br.sms.agenttask.service.impl;

import com.alibaba.fastjson.JSON;
import com.br.sms.agentcommon.common.enums.MessageTypeEnum;
import com.br.sms.agentcommon.common.enums.SessionStatusEnum;
import com.br.sms.agentcommon.common.enums.TaskStatusEnum;
import com.br.sms.agentcommon.dto.UserReplyMqPayload;
import com.br.sms.agentcommon.entity.*;
import com.br.sms.agentcommon.mapper.*;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agenttask.provider.SmsEngineService;
import com.br.sms.agenttask.provider.LlmService;
import com.br.sms.agentcommon.redis.RedisLockService;
import com.br.sms.agentcommon.service.SessionMessageForLlmService;
import com.br.sms.agentcommon.llm.dto.LlmDecisionResponse;
import com.br.sms.agenttask.provider.dto.SmsSendRequest;
import com.br.sms.agenttask.provider.dto.SmsSendResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.quality.Strictness;
import org.mockito.junit.jupiter.MockitoSettings;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 用户回复异步处理服务单元测试（阶段二：消费 MQ 后处理）
 * 对应 .cursor/tests/reply/客户回复.test.md 场景 2.1～2.5
 */
@ExtendWith(MockitoExtension.class)
class ReplyProcessServiceImplTest {

    @Mock
    private SmsSessionMapper sessionMapper;
    @Mock
    private SmsTaskMapper taskMapper;
    @Mock
    private SmsStrategyMapper strategyMapper;
    @Mock
    private SmsAgentConfigMapper agentConfigMapper;
    @Mock
    private SmsTemplateTagBindingMapper templateTagBindingMapper;
    @Mock
    private SmsTemplateMapper templateMapper;
    @Mock
    private SmsMessageMapper messageMapper;
    @Mock
    private SmsLlmLogMapper llmLogMapper;
    @Mock
    private SmsAgentPromptRouteMapper promptRouteMapper;
    @Mock
    private SmsCaseMapper caseMapper;
    @Mock
    private SmsApiCodeConfigMapper apiCodeConfigMapper;
    @Mock
    private SmsEngineService smsEngineService;
    @Mock
    private LlmService llmService;
    @Mock
    private AlarmApiClient alarmClient;
    @Mock
    private SessionMessageForLlmService sessionMessageForLlmService;
    @Mock
    private RedisLockService redisLockService;

    @InjectMocks
    private ReplyProcessServiceImpl replyProcessService;

    private static SmsSession session(long id, int status, long taskId, long caseId) {
        SmsSession s = new SmsSession();
        s.setId(id);
        s.setStatus(status);
        s.setTaskId(taskId);
        s.setCaseId(caseId);
        s.setApiCode("3700001");
        s.setPhone("13800138000");
        s.setLastRequestId("REQ_OLD");
        return s;
    }

    private static SmsTask task(long id, int status, long strategyId) {
        SmsTask t = new SmsTask();
        t.setId(id);
        t.setStatus(status);
        t.setStrategyId(strategyId);
        return t;
    }

    private static SmsStrategy strategy(long id, long agentConfigId) {
        SmsStrategy s = new SmsStrategy();
        s.setId(id);
        s.setAgentConfigId(agentConfigId);
        s.setApiCode("3700001");
        return s;
    }

    private static SmsAgentConfig agentConfig(long id) {
        SmsAgentConfig a = new SmsAgentConfig();
        a.setId(id);
        a.setBusinessRulePrompt("rule");
        return a;
    }

    private static SmsCase smsCase(long id, String apiCode) {
        SmsCase c = new SmsCase();
        c.setId(id);
        c.setApiCode(apiCode);
        c.setPhone("13800138000");
        c.setProvince("浙江");
        c.setRegLocation("嘉兴");
        c.setTelOpt(1);
        return c;
    }

    private static SmsApiCodeConfig apiCodeConfig(String cid) {
        SmsApiCodeConfig a = new SmsApiCodeConfig();
        a.setApiCode("3700001");
        a.setCid(cid);
        return a;
    }

    private static SmsTemplate templateWithEngineId(long engineTemplateId, String keyName, String body) {
        SmsTemplate t = new SmsTemplate();
        t.setId(1981128L);
        t.setEngineTemplateId(engineTemplateId);
        t.setKeyName(keyName);
        t.setBody(body != null ? body : "");
        return t;
    }

    private static LlmDecisionResponse decisionResponse(long selectedTemplateId, Map<String, Object> variables) {
        LlmDecisionResponse r = new LlmDecisionResponse();
        r.setSelectedTemplateId(selectedTemplateId);
        r.setThought("决策思考");
        r.setConfidence(0.95);
        r.setVariables(variables != null ? variables : Map.of());
        return r;
    }

    private static com.br.sms.agentcommon.llm.dto.DecisionLlmCallResult decisionCallResult(long selectedTemplateId, Map<String, Object> variables) {
        return new com.br.sms.agentcommon.llm.dto.DecisionLlmCallResult(
                decisionResponse(selectedTemplateId, variables), "000000", null, null, null);
    }

    private static String mqBody(long messageId) {
        UserReplyMqPayload p = new UserReplyMqPayload();
        p.setMessageId(messageId);
        p.setIdempotentKey(messageId);
        return JSON.toJSONString(p);
    }

    private static SmsMessage anchorReceive(long messageId, long sessionId, LocalDateTime createdAt) {
        SmsMessage m = new SmsMessage();
        m.setId(messageId);
        m.setSessionId(sessionId);
        m.setMessageType(MessageTypeEnum.RECEIVE.getCode());
        m.setCreateTime(createdAt);
        return m;
    }

    private static SmsMessage gateBatchRow(long messageId, String content, LocalDateTime createdAt) {
        SmsMessage m = new SmsMessage();
        m.setId(messageId);
        m.setContent(content);
        m.setCreateTime(createdAt);
        m.setReceiveStatus(0);
        return m;
    }

    private void stubAggregationGate(long anchorMessageId, SmsMessage anchor, SmsSession lockedSession, SmsMessage batchRow) {
        when(messageMapper.selectById(anchorMessageId)).thenReturn(anchor);
        when(sessionMapper.selectById(lockedSession.getId())).thenReturn(lockedSession);
        when(redisLockService.tryLockWithWait(anyString(), anyString(), anyLong(), any())).thenReturn(true);
        when(messageMapper.selectCount(any())).thenReturn(0L);
        when(messageMapper.selectList(any()))
                .thenReturn(List.of(batchRow))
                .thenReturn(List.of(batchRow))
                .thenReturn(Collections.emptyList());
        when(messageMapper.update(isNull(), any(UpdateWrapper.class))).thenReturn(1);
    }

    @Test
    @DisplayName("场景 2.1：正常 — 完整处理链，写 llm_log、message、更新 session、调发送")
    void process_success() {
        LocalDateTime anchorTime = LocalDateTime.of(2026, 1, 15, 10, 0);
        long anchorId = 501L;
        SmsSession session = session(100L, 2, 10L, 5L);
        SmsMessage anchor = anchorReceive(anchorId, 100L, anchorTime);
        SmsMessage batchRow = gateBatchRow(anchorId, "用户上行聚合", anchorTime);
        stubAggregationGate(anchorId, anchor, session, batchRow);

        SmsTask task = task(10L, TaskStatusEnum.RUNNING.getCode(), 1L);
        SmsStrategy strategy = strategy(1L, 1L);
        SmsAgentConfig agentConfig = agentConfig(1L);
        SmsTemplateTagBinding binding = new SmsTemplateTagBinding();
        binding.setEngineTemplateId(20001L);
        SmsCase smsCase = smsCase(5L, "3700001");
        SmsApiCodeConfig apiCodeConfig = apiCodeConfig("1396");

        when(sessionMapper.selectById(100L)).thenReturn(session);
        when(taskMapper.selectById(10L)).thenReturn(task);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(strategyMapper.selectOne(any())).thenReturn(strategy);
        when(agentConfigMapper.selectById(1L)).thenReturn(agentConfig);
        when(promptRouteMapper.selectOne(any())).thenReturn(null);
        when(templateTagBindingMapper.selectList(any())).thenReturn(List.of(binding));
        when(templateMapper.selectByApiCodeAndEngineTemplateId("3700001", 20001L)).thenReturn(templateWithEngineId(20001L, "KEY", "hello"));
        when(sessionMessageForLlmService.listMessagesForLlm(eq(100L), any())).thenReturn(Collections.emptyList());
        when(llmService.getLlmMerchantIdForDecision(1L)).thenReturn("20240788");
        when(llmService.decision(any())).thenReturn(decisionCallResult(20001L, Map.of()));
        when(caseMapper.selectById(5L)).thenReturn(smsCase);
        when(apiCodeConfigMapper.selectOne(any())).thenReturn(apiCodeConfig);

        SmsSendResponse sendResponse = new SmsSendResponse();
        sendResponse.setSuccess(true);
        when(smsEngineService.sendSms(any(SmsSendRequest.class))).thenReturn(sendResponse);

        replyProcessService.process(mqBody(anchorId));

        ArgumentCaptor<SmsLlmLog> llmLogCaptor = ArgumentCaptor.forClass(SmsLlmLog.class);
        verify(llmLogMapper).insert(llmLogCaptor.capture());
        assertThat(llmLogCaptor.getValue().getReceiveMessageIds()).isEqualTo(String.valueOf(anchorId));

        ArgumentCaptor<SmsMessage> messageCaptor = ArgumentCaptor.forClass(SmsMessage.class);
        verify(messageMapper).insert(messageCaptor.capture());
        SmsMessage insertedMessage = messageCaptor.getValue();
        assertThat(insertedMessage.getMessageType()).isEqualTo(MessageTypeEnum.SEND.getCode());
        assertThat(insertedMessage.getSessionId()).isEqualTo(100L);
        assertThat(insertedMessage.getEngineTemplateId()).isEqualTo(20001L);
        assertThat(insertedMessage.getLlmThought()).isNotBlank();
        assertThat(insertedMessage.getLlmThought()).contains("\"thought\"");
        assertThat(insertedMessage.getLlmThought()).contains("\"selected_template\":20001");
        assertThat(insertedMessage.getLlmThought()).contains("\"variables\"");
        assertThat(insertedMessage.getLlmThought()).contains("\"confidence\"");

        ArgumentCaptor<SmsSendRequest> sendRequestCaptor = ArgumentCaptor.forClass(SmsSendRequest.class);
        verify(smsEngineService).sendSms(sendRequestCaptor.capture());
        SmsSendRequest sendRequest = sendRequestCaptor.getValue();
        assertThat(sendRequest.getTemplateId()).isEqualTo(20001L);
        assertThat(sendRequest.getApiCode()).isEqualTo("3700001");
        assertThat(sendRequest.getCompId()).isEqualTo(1396);
        assertThat(sendRequest.getPhone()).isEqualTo("13800138000");
        assertThat(sendRequest.getAreaProvince()).isEqualTo("浙江");
        assertThat(sendRequest.getAreaCity()).isEqualTo("嘉兴");
        assertThat(sendRequest.getTelOperatorType()).isEqualTo(1);

        verify(sessionMapper).update(any(), any());
        verify(redisLockService).unlock(anyString(), anyString());
    }

    @Test
    @DisplayName("场景 2.2：case_status=4 手动终止，不写 log/message、不调发送")
    void process_caseStatusManualStop_skip() {
        LocalDateTime anchorTime = LocalDateTime.of(2026, 1, 15, 11, 0);
        long anchorId = 502L;
        SmsSession session = session(101L, 4, 10L, 5L);
        stubAggregationGate(anchorId, anchorReceive(anchorId, 101L, anchorTime), session,
                gateBatchRow(anchorId, "x", anchorTime));
        when(sessionMapper.selectById(101L)).thenReturn(session);

        replyProcessService.process(mqBody(anchorId));

        verify(llmLogMapper, never()).insert(any(SmsLlmLog.class));
        verify(messageMapper, never()).insert(any(SmsMessage.class));
        verify(smsEngineService, never()).sendSms(any());
        verify(sessionMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("场景 2.3：task.status=3 已完成，不写 log/message、不调发送")
    void process_taskCompleted_skip() {
        LocalDateTime anchorTime = LocalDateTime.of(2026, 1, 15, 12, 0);
        long anchorId = 503L;
        SmsSession session = session(102L, 2, 11L, 5L);
        SmsTask task = task(11L, TaskStatusEnum.COMPLETED.getCode(), 1L);
        stubAggregationGate(anchorId, anchorReceive(anchorId, 102L, anchorTime), session,
                gateBatchRow(anchorId, "x", anchorTime));
        when(sessionMapper.selectById(102L)).thenReturn(session);
        when(taskMapper.selectById(11L)).thenReturn(task);

        replyProcessService.process(mqBody(anchorId));

        verify(llmLogMapper, never()).insert(any(SmsLlmLog.class));
        verify(messageMapper, never()).insert(any(SmsMessage.class));
        verify(smsEngineService, never()).sendSms(any());
        verify(sessionMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("场景 2.4：session 不存在，不写 log/message、不调发送")
    void process_sessionNotFound_skip() {
        LocalDateTime anchorTime = LocalDateTime.of(2026, 1, 15, 13, 0);
        long anchorId = 599L;
        SmsSession lockRow = session(999L, 2, 10L, 5L);
        when(messageMapper.selectById(anchorId)).thenReturn(anchorReceive(anchorId, 999L, anchorTime));
        when(sessionMapper.selectById(999L)).thenReturn(lockRow, null);
        when(redisLockService.tryLockWithWait(anyString(), anyString(), anyLong(), any())).thenReturn(true);
        when(messageMapper.selectCount(any())).thenReturn(0L);
        when(messageMapper.selectList(any()))
                .thenReturn(List.of(gateBatchRow(anchorId, "x", anchorTime)))
                .thenReturn(List.of(gateBatchRow(anchorId, "x", anchorTime)))
                .thenReturn(Collections.emptyList());
        when(messageMapper.update(isNull(), any(UpdateWrapper.class))).thenReturn(1);

        replyProcessService.process(mqBody(anchorId));

        verify(llmLogMapper, never()).insert(any(SmsLlmLog.class));
        verify(messageMapper, never()).insert(any(SmsMessage.class));
        verify(smsEngineService, never()).sendSms(any());
    }

    @Test
    @DisplayName("场景 2.5：无候选模板时，不写 log、不调发送，直接 return success")
    void process_noCandidates_skip() {
        LocalDateTime anchorTime = LocalDateTime.of(2026, 1, 15, 14, 0);
        long anchorId = 504L;
        SmsSession session = session(103L, 2, 10L, 5L);
        SmsTask task = task(10L, TaskStatusEnum.RUNNING.getCode(), 1L);
        SmsStrategy strategy = strategy(1L, 1L);
        SmsAgentConfig agentConfig = agentConfig(1L);
        stubAggregationGate(anchorId, anchorReceive(anchorId, 103L, anchorTime), session,
                gateBatchRow(anchorId, "x", anchorTime));
        when(sessionMapper.selectById(103L)).thenReturn(session);
        when(taskMapper.selectById(10L)).thenReturn(task);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(agentConfigMapper.selectById(1L)).thenReturn(agentConfig);
        when(templateTagBindingMapper.selectList(any())).thenReturn(Collections.emptyList());

        replyProcessService.process(mqBody(anchorId));

        verify(llmLogMapper, never()).insert(any(SmsLlmLog.class));
        verify(smsEngineService, never()).sendSms(any());
        verify(messageMapper, never()).insert(any(SmsMessage.class));
        verify(sessionMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("场景 2.6：session 存在但 case 不存在，校验阶段失败，不写 llm_log、不调发送")
    void process_caseNotFound_skip() {
        LocalDateTime anchorTime = LocalDateTime.of(2026, 1, 15, 15, 0);
        long anchorId = 505L;
        SmsSession session = session(104L, 2, 10L, 999L);
        SmsTask task = task(10L, TaskStatusEnum.RUNNING.getCode(), 1L);
        SmsStrategy strategy = strategy(1L, 1L);
        SmsAgentConfig agentConfig = agentConfig(1L);
        SmsTemplateTagBinding binding = new SmsTemplateTagBinding();
        binding.setEngineTemplateId(20001L);
        stubAggregationGate(anchorId, anchorReceive(anchorId, 104L, anchorTime), session,
                gateBatchRow(anchorId, "x", anchorTime));
        when(sessionMapper.selectById(104L)).thenReturn(session);
        when(taskMapper.selectById(10L)).thenReturn(task);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(agentConfigMapper.selectById(1L)).thenReturn(agentConfig);
        when(templateTagBindingMapper.selectList(any())).thenReturn(List.of(binding));
        when(templateMapper.selectByApiCodeAndEngineTemplateId("3700001", 20001L)).thenReturn(templateWithEngineId(20001L, "KEY", "hello"));
        when(caseMapper.selectById(999L)).thenReturn(null);

        replyProcessService.process(mqBody(anchorId));

        verify(llmLogMapper, never()).insert(any(SmsLlmLog.class));
        verify(smsEngineService, never()).sendSms(any());
        verify(messageMapper, never()).insert(any(SmsMessage.class));
    }

    @Test
    @DisplayName("客户回复对接大模型：模板含变量时，content 填充、llm_thought 含 variables、template_id=engine_template_id")
    void process_success_withTemplateVariables() {
        LocalDateTime anchorTime = LocalDateTime.of(2026, 1, 16, 10, 0);
        long anchorId = 506L;
        SmsSession session = session(105L, SessionStatusEnum.INTERACTING.getCode(), 10L, 5L);
        stubAggregationGate(anchorId, anchorReceive(anchorId, 105L, anchorTime), session,
                gateBatchRow(anchorId, "上行", anchorTime));
        SmsTask task = task(10L, TaskStatusEnum.RUNNING.getCode(), 1L);
        SmsStrategy strategy = strategy(1L, 1L);
        SmsAgentConfig agentConfig = agentConfig(1L);
        SmsTemplateTagBinding binding = new SmsTemplateTagBinding();
        binding.setEngineTemplateId(20002L);
        String bodyWithVar = "尊敬的用户${name}，您好。";
        when(sessionMapper.selectById(105L)).thenReturn(session);
        when(taskMapper.selectById(10L)).thenReturn(task);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(strategyMapper.selectOne(any())).thenReturn(strategy);
        when(agentConfigMapper.selectById(1L)).thenReturn(agentConfig);
        when(promptRouteMapper.selectOne(any())).thenReturn(null);
        when(templateTagBindingMapper.selectList(any())).thenReturn(List.of(binding));
        when(templateMapper.selectByApiCodeAndEngineTemplateId("3700001", 20002L)).thenReturn(templateWithEngineId(20002L, "KEY_NAME", bodyWithVar));
        when(llmService.getLlmMerchantIdForDecision(1L)).thenReturn("20240788");
        when(llmService.decision(any())).thenReturn(decisionCallResult(20002L, Map.of("name", "mock_value")));
        when(caseMapper.selectById(5L)).thenReturn(smsCase(5L, "3700001"));
        when(apiCodeConfigMapper.selectOne(any())).thenReturn(apiCodeConfig("1396"));

        SmsSendResponse sendResponse = new SmsSendResponse();
        sendResponse.setSuccess(true);
        when(smsEngineService.sendSms(any(SmsSendRequest.class))).thenReturn(sendResponse);

        replyProcessService.process(mqBody(anchorId));

        ArgumentCaptor<SmsMessage> messageCaptor = ArgumentCaptor.forClass(SmsMessage.class);
        verify(messageMapper).insert(messageCaptor.capture());
        SmsMessage msg = messageCaptor.getValue();
        assertThat(msg.getContent()).isEqualTo("尊敬的用户mock_value，您好。");
        assertThat(msg.getEngineTemplateId()).isEqualTo(20002L);
        assertThat(msg.getLlmThought()).contains("\"variables\"");
        assertThat(msg.getLlmThought()).contains("mock_value");

        ArgumentCaptor<SmsSendRequest> sendCaptor = ArgumentCaptor.forClass(SmsSendRequest.class);
        verify(smsEngineService).sendSms(sendCaptor.capture());
        assertThat(sendCaptor.getValue().getContent()).isEqualTo("尊敬的用户mock_value，您好。");
        assertThat(sendCaptor.getValue().getTemplateId()).isEqualTo(20002L);
    }

    @Test
    @DisplayName("客户回复对接大模型：extract 按 key 合并 — session 原有 extract，LLM 返回 variables 合并后写回")
    @SuppressWarnings("unchecked")
    void process_success_extractMerge() {
        LocalDateTime anchorTime = LocalDateTime.of(2026, 1, 16, 11, 0);
        long anchorId = 507L;
        SmsSession session = session(106L, SessionStatusEnum.INTERACTING.getCode(), 10L, 5L);
        session.setExtract("{\"previous\":\"value\"}");
        stubAggregationGate(anchorId, anchorReceive(anchorId, 106L, anchorTime), session,
                gateBatchRow(anchorId, "x", anchorTime));
        SmsTask task = task(10L, TaskStatusEnum.RUNNING.getCode(), 1L);
        SmsStrategy strategy = strategy(1L, 1L);
        SmsAgentConfig agentConfig = agentConfig(1L);
        SmsTemplateTagBinding binding = new SmsTemplateTagBinding();
        binding.setEngineTemplateId(20001L);
        when(sessionMapper.selectById(106L)).thenReturn(session);
        when(taskMapper.selectById(10L)).thenReturn(task);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(strategyMapper.selectOne(any())).thenReturn(strategy);
        when(agentConfigMapper.selectById(1L)).thenReturn(agentConfig);
        when(promptRouteMapper.selectOne(any())).thenReturn(null);
        when(templateTagBindingMapper.selectList(any())).thenReturn(List.of(binding));
        when(templateMapper.selectByApiCodeAndEngineTemplateId("3700001", 20001L)).thenReturn(templateWithEngineId(20001L, "KEY", "hello"));
        when(llmService.getLlmMerchantIdForDecision(1L)).thenReturn("20240788");
        when(llmService.decision(any())).thenReturn(decisionCallResult(20001L, Map.of()));
        when(caseMapper.selectById(5L)).thenReturn(smsCase(5L, "3700001"));
        when(apiCodeConfigMapper.selectOne(any())).thenReturn(apiCodeConfig("1396"));

        SmsSendResponse sendResponse = new SmsSendResponse();
        sendResponse.setSuccess(true);
        when(smsEngineService.sendSms(any(SmsSendRequest.class))).thenReturn(sendResponse);

        replyProcessService.process(mqBody(anchorId));

        ArgumentCaptor<UpdateWrapper<SmsSession>> updateCaptor = ArgumentCaptor.forClass(UpdateWrapper.class);
        verify(sessionMapper).update(any(), updateCaptor.capture());
        assertThat(updateCaptor.getValue().getSqlSet()).contains("extract");
    }

    @Test
    @DisplayName("客户回复对接大模型：短信引擎发送失败时先落库 message(待发送)再更新为失败，不更新 session")
    @MockitoSettings(strictness = Strictness.LENIENT)
    void process_engineSendFail_noMessageNoSessionUpdate() {
        LocalDateTime anchorTime = LocalDateTime.of(2026, 1, 16, 12, 0);
        long anchorId = 508L;
        SmsSession session = session(107L, SessionStatusEnum.INTERACTING.getCode(), 10L, 5L);
        stubAggregationGate(anchorId, anchorReceive(anchorId, 107L, anchorTime), session,
                gateBatchRow(anchorId, "x", anchorTime));
        SmsTask task = task(10L, TaskStatusEnum.RUNNING.getCode(), 1L);
        SmsStrategy strategy = strategy(1L, 1L);
        SmsAgentConfig agentConfig = agentConfig(1L);
        SmsTemplateTagBinding binding = new SmsTemplateTagBinding();
        binding.setEngineTemplateId(20001L);
        when(sessionMapper.selectById(107L)).thenReturn(session);
        when(taskMapper.selectById(10L)).thenReturn(task);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(strategyMapper.selectOne(any())).thenReturn(strategy);
        when(agentConfigMapper.selectById(1L)).thenReturn(agentConfig);
        when(promptRouteMapper.selectOne(any())).thenReturn(null);
        when(templateTagBindingMapper.selectList(any())).thenReturn(List.of(binding));
        when(templateMapper.selectByApiCodeAndEngineTemplateId("3700001", 20001L)).thenReturn(templateWithEngineId(20001L, "KEY", "hello"));
        when(messageMapper.selectOne(any())).thenReturn(null);
        doAnswer(invocation -> {
            SmsMessage msg = invocation.getArgument(0, SmsMessage.class);
            msg.setId(1L);
            return null;
        }).when(messageMapper).insert(any(SmsMessage.class));
        when(llmService.getLlmMerchantIdForDecision(1L)).thenReturn("20240788");
        when(llmService.decision(any())).thenReturn(decisionCallResult(20001L, Map.of()));
        when(caseMapper.selectById(5L)).thenReturn(smsCase(5L, "3700001"));
        when(apiCodeConfigMapper.selectOne(any())).thenReturn(apiCodeConfig("1396"));

        SmsSendResponse sendResponse = new SmsSendResponse();
        sendResponse.setSuccess(false);
        when(smsEngineService.sendSms(any(SmsSendRequest.class))).thenReturn(sendResponse);

        replyProcessService.process(mqBody(anchorId));

        verify(llmLogMapper).insert(any(SmsLlmLog.class));
        verify(messageMapper).insert(any(SmsMessage.class));
        verify(messageMapper, times(2)).update(any(), any());
        verify(sessionMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("场景 2.5b：有候选模板但 LLM 返回 null 时，写 llm_log、不调发送不落库")
    @MockitoSettings(strictness = Strictness.LENIENT)
    void process_decisionNull_skip() {
        LocalDateTime anchorTime = LocalDateTime.of(2026, 1, 16, 13, 0);
        long anchorId = 509L;
        SmsSession session = session(108L, 2, 10L, 5L);
        stubAggregationGate(anchorId, anchorReceive(anchorId, 108L, anchorTime), session,
                gateBatchRow(anchorId, "x", anchorTime));
        SmsTask task = task(10L, TaskStatusEnum.RUNNING.getCode(), 1L);
        SmsStrategy strategy = strategy(1L, 1L);
        SmsAgentConfig agentConfig = agentConfig(1L);
        SmsTemplateTagBinding binding = new SmsTemplateTagBinding();
        binding.setEngineTemplateId(20001L);
        when(sessionMapper.selectById(108L)).thenReturn(session);
        when(taskMapper.selectById(10L)).thenReturn(task);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(strategyMapper.selectOne(any())).thenReturn(strategy);
        when(agentConfigMapper.selectById(1L)).thenReturn(agentConfig);
        when(promptRouteMapper.selectOne(any())).thenReturn(null);
        when(templateTagBindingMapper.selectList(any())).thenReturn(List.of(binding));
        when(templateMapper.selectByApiCodeAndEngineTemplateId("3700001", 20001L)).thenReturn(templateWithEngineId(20001L, "KEY", "hello"));
        when(messageMapper.selectOne(any())).thenReturn(null);
        when(sessionMessageForLlmService.listMessagesForLlm(eq(108L), any())).thenReturn(Collections.emptyList());
        when(llmService.getLlmMerchantIdForDecision(1L)).thenReturn("20240788");
        when(llmService.decision(any())).thenReturn(new com.br.sms.agentcommon.llm.dto.DecisionLlmCallResult(null, "000000", null, "{}", "{}"));
        when(caseMapper.selectById(5L)).thenReturn(smsCase(5L, "3700001"));

        replyProcessService.process(mqBody(anchorId));

        verify(llmLogMapper).insert(any(SmsLlmLog.class));
        verify(smsEngineService, never()).sendSms(any());
        verify(messageMapper, never()).insert(any(SmsMessage.class));
    }

    @Test
    @DisplayName("DECISION 路由未配置时，第一步校验失败并告警，不调用 LLM、不调发送")
    void process_decisionRouteNotConfigured_alarmAndSkip() {
        LocalDateTime anchorTime = LocalDateTime.of(2026, 1, 16, 14, 0);
        long anchorId = 510L;
        SmsSession session = session(109L, 2, 10L, 5L);
        stubAggregationGate(anchorId, anchorReceive(anchorId, 109L, anchorTime), session,
                gateBatchRow(anchorId, "x", anchorTime));
        SmsTask task = task(10L, TaskStatusEnum.RUNNING.getCode(), 1L);
        SmsStrategy strategy = strategy(1L, 1L);
        SmsAgentConfig agentConfig = agentConfig(1L);
        SmsTemplateTagBinding binding = new SmsTemplateTagBinding();
        binding.setEngineTemplateId(20001L);
        when(sessionMapper.selectById(109L)).thenReturn(session);
        when(taskMapper.selectById(10L)).thenReturn(task);
        when(strategyMapper.selectById(1L)).thenReturn(strategy);
        when(agentConfigMapper.selectById(1L)).thenReturn(agentConfig);
        when(templateTagBindingMapper.selectList(any())).thenReturn(List.of(binding));
        when(templateMapper.selectByApiCodeAndEngineTemplateId("3700001", 20001L)).thenReturn(templateWithEngineId(20001L, "KEY", "hello"));
        when(caseMapper.selectById(5L)).thenReturn(smsCase(5L, "3700001"));
        when(llmService.getLlmMerchantIdForDecision(1L)).thenReturn(null);

        replyProcessService.process(mqBody(anchorId));

        verify(llmService, never()).decision(any());
        verify(alarmClient).sendAlarm(anyString(), eq("用户回复校验异常"), anyString());
        verify(llmLogMapper, never()).insert(any(SmsLlmLog.class));
        verify(smsEngineService, never()).sendSms(any());
        verify(messageMapper, never()).insert(any(SmsMessage.class));
    }

    @Test
    @DisplayName("MQ 消息体为 null 时不查库")
    void process_sessionIdNull_skip() {
        replyProcessService.process(null);
        verify(sessionMapper, never()).selectById(any());
        verify(redisLockService, never()).tryLockWithWait(anyString(), anyString(), anyLong(), any());
        verify(messageMapper, never()).selectById(any());
    }

    @Test
    @DisplayName("MQ 消息体无法解析为 messageId 时告警且不查锚点")
    void process_malformedMessageBody_invalid() {
        replyProcessService.process("not-a-message-id");
        verify(messageMapper, never()).selectById(any());
        verify(alarmClient).sendAlarm(contains("messageId"), eq("用户回复校验异常"), anyString());
    }
}

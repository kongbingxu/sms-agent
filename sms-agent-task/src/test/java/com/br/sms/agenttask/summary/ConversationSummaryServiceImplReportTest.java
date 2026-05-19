package com.br.sms.agenttask.summary;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.dto.ChatMessageForLlm;
import com.br.sms.agentcommon.entity.SmsAgentDefaultConfig;
import com.br.sms.agentcommon.entity.SmsCase;
import com.br.sms.agentcommon.entity.SmsSession;
import com.br.sms.agentcommon.entity.SmsStrategy;
import com.br.sms.agentcommon.entity.SmsTask;
import com.br.sms.agentcommon.llm.LlmAppGenerateClient;
import com.br.sms.agentcommon.mapper.SmsAgentDefaultConfigMapper;
import com.br.sms.agentcommon.mapper.SmsAgentPromptRouteMapper;
import com.br.sms.agentcommon.mapper.SmsCaseMapper;
import com.br.sms.agentcommon.mapper.SmsLlmLogMapper;
import com.br.sms.agentcommon.mapper.SmsMessageMapper;
import com.br.sms.agentcommon.mapper.SmsSessionMapper;
import com.br.sms.agentcommon.mapper.SmsStrategyMapper;
import com.br.sms.agentcommon.mapper.SmsTaskMapper;
import com.br.sms.agentcommon.marketing.MarketingSmsReportHttpClient;
import com.br.sms.agentcommon.marketing.dto.MarketingSmsReportRequest;
import com.br.sms.agentcommon.service.SessionMessageForLlmService;
import com.br.sms.agentcommon.service.impl.ConversationSummaryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 对话总结任务流程中营销上报：无用户回复时跳过 LLM，仍会走 {@link MarketingSmsReportHttpClient#postReport}。
 */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class ConversationSummaryServiceImplReportTest {

    @Mock
    private SmsAgentDefaultConfigMapper defaultConfigMapper;
    @Mock
    private SmsTaskMapper taskMapper;
    @Mock
    private SmsStrategyMapper strategyMapper;
    @Mock
    private SmsSessionMapper sessionMapper;
    @Mock
    private SmsMessageMapper messageMapper;
    @Mock
    private SmsAgentPromptRouteMapper promptRouteMapper;
    @Mock
    private LlmAppGenerateClient llmAppGenerateClient;
    @Mock
    private SmsLlmLogMapper llmLogMapper;
    @Mock
    private SessionMessageForLlmService sessionMessageForLlmService;
    @Mock
    private AlarmApiClient alarmClient;
    @Mock
    private SmsCaseMapper caseMapper;
    @Mock
    private MarketingSmsReportHttpClient marketingSmsReportHttpClient;

    @InjectMocks
    private ConversationSummaryServiceImpl conversationSummaryService;

    private SmsTask task;
    private SmsStrategy strategy;
    private SmsSession session;
    private SmsCase smsCase;

    @BeforeEach
    void setUp() {
        task = new SmsTask();
        task.setId(10L);
        task.setStrategyId(100L);

        strategy = new SmsStrategy();
        strategy.setId(100L);
        strategy.setStrategyName("测试策略");
        strategy.setAgentConfigId(1L);

        session = new SmsSession();
        session.setId(200L);
        session.setTaskId(10L);
        session.setCaseId(300L);

        smsCase = new SmsCase();
        smsCase.setId(300L);
        smsCase.setApiCode("7412125");
        smsCase.setRequestId("req-001");
        smsCase.setPhone("13800138000");
        smsCase.setEncrypt("plain");

        SmsAgentDefaultConfig cfg = new SmsAgentDefaultConfig();
        cfg.setKey("SUMMARY");
        cfg.setValue("prompt");
        cfg.setIsDelete(0);
        when(defaultConfigMapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(cfg);
    }

    @Test
    void processTask_buildsMarketingRequest_whenSessionHasNoReceive_skipsLlm() {
        when(strategyMapper.selectById(100L)).thenReturn(strategy);
        when(sessionMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(session))
                .thenReturn(List.of());
        when(messageMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(0L).thenReturn(3L);
        when(caseMapper.selectById(300L)).thenReturn(smsCase);
        ChatMessageForLlm m1 = new ChatMessageForLlm("r", "hi", 1000L);
        when(sessionMessageForLlmService.listMessagesForLlm(eq(200L), any())).thenReturn(List.of(m1));

        conversationSummaryService.processTask(task);

        ArgumentCaptor<MarketingSmsReportRequest> captor = ArgumentCaptor.forClass(MarketingSmsReportRequest.class);
        verify(marketingSmsReportHttpClient).postReport(captor.capture());
        MarketingSmsReportRequest req = captor.getValue();
        assertThat(req.getApiCode()).isEqualTo("7412125");
        assertThat(req.getRequestId()).isEqualTo("req-001");
        assertThat(req.getSendTo()).isEqualTo("13800138000");
        assertThat(req.getSendNum()).isEqualTo(3);
        assertThat(req.getContent().getStrategyId()).isEqualTo("100");
        assertThat(req.getContent().getStrategyName()).isEqualTo("测试策略");
        assertThat(req.getContent().getChatHistory()).hasSize(1);
        verify(taskMapper).updateById(org.mockito.ArgumentMatchers.<SmsTask>any());
    }
}

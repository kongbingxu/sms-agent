package com.br.sms.agenttask.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.*;
import com.br.sms.agentcommon.entity.*;
import com.br.sms.agentcommon.mapper.*;
import com.br.sms.agentcommon.aop.RetryableException;
import com.br.sms.agentcommon.util.AgentSilentWindowHelper;
import com.br.sms.agentcommon.util.JsonUtil;
import com.br.sms.agentcommon.util.PhoneUtil;
import com.br.sms.agentcommon.util.ValidationFillResult;
import com.br.sms.agenttask.provider.SmsEngineService;
import com.br.sms.agenttask.provider.dto.SmsSendRequest;
import com.br.sms.agenttask.provider.dto.SmsSendResponse;
import com.br.sms.agenttask.service.FirstReachExecuteService;
import com.br.sms.agentcommon.util.SnowflakeIdGenerator;
import com.br.sms.agentcommon.util.TemplateVariableFiller;
import com.fasterxml.jackson.core.type.TypeReference;
import com.middleheaven.tpdynamicmetric.executor.TpDynamicExecutor;
import com.middleheaven.tpdynamicmetric.executor.TpDynamicExecutorFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 首次触达执行服务实现：单任务链路（策略→配置→模板→案例→发送→落库），不调用 LLM。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FirstReachExecuteServiceImpl implements FirstReachExecuteService {

    /** 分页查询每页条数，避免一次加载过多；游标分页避免深度分页 */
    private static final int PAGE_SIZE = 10000;
    private static final int BATCH_SIZE = 100;

    private final SmsTaskMapper taskMapper;
    private final SmsStrategyMapper strategyMapper;
    private final SmsAgentConfigMapper agentConfigMapper;
    private final SmsCaseMapper caseMapper;
    private final SmsTemplateMapper templateMapper;
    private final SmsSessionMapper sessionMapper;
    private final SmsMessageMapper messageMapper;
    private final SmsApiCodeConfigMapper apiCodeConfigMapper;
    private final SmsEngineService smsEngineService;
    private final AlarmApiClient alarmApiClient;
    private final TpDynamicExecutor threadPool = TpDynamicExecutorFactory.getThreadPool(ThreadPoolNameEnum.FIRST_REACH_EXECUTE.getName(),
            50, 50);

    @Override
    public void execute(SmsTask task) {
        Long taskId = task.getId();
        SmsStrategy strategy = strategyMapper.selectById(task.getStrategyId());
        if (strategy == null) {
            markTaskExecutionFailed(task, "首次触达策略不存在");
            return;
        }
        SmsAgentConfig agentConfig = strategy.getAgentConfigId() != null
                ? agentConfigMapper.selectById(strategy.getAgentConfigId())
                : null;
        LocalDateTime now = LocalDateTime.now();
        if (agentConfig != null
                && AgentSilentWindowHelper.isNowInSilentWindow(now, agentConfig.getSlientStartTime(), agentConfig.getSlientEndTime())) {
            log.warn("首次触达跳过：当前处于编排静默时段，taskId={}", taskId);
            return;
        }
        Long initialEngineTemplateId = (agentConfig != null && agentConfig.getInitialTemplateId() != null)
                ? agentConfig.getInitialTemplateId()
                : null;
        if (initialEngineTemplateId == null) {
            markTaskExecutionFailed(task, "首次触达 initial_template_id 为空");
            return;
        }
        SmsTemplate template = templateMapper.selectByApiCodeAndEngineTemplateId(strategy.getApiCode(), initialEngineTemplateId);
        if (template == null) {
            markTaskExecutionFailed(task, "首次触达模板不存在");
            return;
        }
        Long lastId = null;
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        while (true) {
            SmsTask currentTask = taskMapper.selectById(task.getId());
            if (currentTask != null && TaskStatusEnum.COMPLETED.getCode().equals(currentTask.getStatus())) {
                break;
            }
            LambdaQueryWrapper<SmsCase> caseWrapper = new LambdaQueryWrapper<>();
            caseWrapper.eq(SmsCase::getTaskId, taskId)
                    .eq(SmsCase::getStatus, CaseStatusEnum.PENDING.getCode())
                    .orderByAsc(SmsCase::getId);
            if (lastId != null) {
                caseWrapper.gt(SmsCase::getId, lastId);
            }
            caseWrapper.last("LIMIT " + PAGE_SIZE);
            List<SmsCase> page = caseMapper.selectList(caseWrapper);
            if (page.isEmpty()) {
                break;
            }

            for (int from = 0; from < page.size(); from += BATCH_SIZE) {
                int to = Math.min(from + BATCH_SIZE, page.size());
                List<SmsCase> batch = new ArrayList<>(page.subList(from, to));
                futures.add(CompletableFuture.runAsync(() -> processBatch(task, batch, template), threadPool));
            }
            lastId = page.get(page.size() - 1).getId();
        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
        SmsTask currentTask = taskMapper.selectById(task.getId());
        if (currentTask != null && TaskStatusEnum.COMPLETED.getCode().equals(currentTask.getStatus())) {
            return;
        }
        task.setStatus(TaskStatusEnum.RUNNING.getCode());
        task.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(task);
    }

    /**
     * 批量处理案件，单案异常仅打印日志。
     */
    private void processBatch(SmsTask task, List<SmsCase> batch, SmsTemplate template) {
        Long taskId = task.getId();
        SmsTask currentTask = taskMapper.selectById(taskId);
        if (currentTask != null && TaskStatusEnum.COMPLETED.getCode().equals(currentTask.getStatus())) {
            return;
        }
        for (SmsCase smsCase : batch) {
            try {
                processOneCase(task, smsCase, template);
            } catch (Exception e) {
                String errorMsg = String.format("首次触达案件发送失败，caseId: %s, taskId: %s", smsCase.getId(), taskId);
                alarmApiClient.sendAlarm(errorMsg + " " + e.getMessage(), "首次触达发送异常", AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
            }
        }
    }

    private void processOneCase(SmsTask task, SmsCase smsCase, SmsTemplate template) {
        String requestId = SnowflakeIdGenerator.getInstance().nextIdStr();

        Map<String, Object> varMap = new HashMap<>();
        if (smsCase.getVariables() != null && !smsCase.getVariables().isBlank()) {
            Map<String, Object> parsed = JsonUtil.fromJson(smsCase.getVariables(), new TypeReference<Map<String, Object>>() {});
            if (parsed == null) {
                String errorMsg = String.format("首次触达 variables JSON 解析失败，caseId: %s, taskId: %s", smsCase.getId(), task.getId());
                alarmApiClient.sendAlarm(errorMsg, "首次触达模板变量异常", AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
                updateCaseStatus(smsCase.getId(), CaseStatusEnum.DATA_EXCEPTION.getCode());
                return;
            }
            varMap = parsed;
        }
        ValidationFillResult fillResult = TemplateVariableFiller.validateAndFill(template.getBody(), varMap);
        if (!fillResult.isSuccess()) {
            String errorMsg = String.format("首次触达模板变量校验失败，caseId: %s, taskId: %s, reason: %s",
                    smsCase.getId(), task.getId(), fillResult.getFailReason());
            alarmApiClient.sendAlarm(errorMsg, "首次触达模板变量异常", AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
            updateCaseStatus(smsCase.getId(), CaseStatusEnum.DATA_EXCEPTION.getCode());
            return;
        }
        String content = fillResult.getFilledContent();

        String decryptedPhone = PhoneUtil.getDecryptedPhone(smsCase.getPhone(), smsCase.getEncrypt());
        if (decryptedPhone == null || decryptedPhone.isBlank()) {
            String errorMsg = String.format("解密手机号为空，禁止调用短信引擎，caseId: %s, taskId: %s", smsCase.getId(), task.getId());
            alarmApiClient.sendAlarm(errorMsg, "短信引擎发送异常", AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
            updateCaseStatus(smsCase.getId(), CaseStatusEnum.DATA_EXCEPTION.getCode());
            return;
        }

        SmsSession session = createSession(task, smsCase, requestId);

        SmsMessage message = new SmsMessage();
        message.setApiCode(task.getApiCode());
        message.setPhone(smsCase.getPhone());
        message.setTaskId(task.getId());
        message.setSessionId(session.getId());
        message.setRequestId(requestId);
        message.setMessageType(MessageTypeEnum.SEND.getCode());
        message.setRound(MessageRoundEnum.FIRST.getCode());
        message.setContent(content);
        message.setEngineTemplateId(template.getEngineTemplateId());
        message.setSendStatus(SendStatusEnum.PENDING_SEND.getCode());
        message.setSendResult(null);
        message.setSendTime(null);
        messageMapper.insert(message);

        SmsSendRequest sendRequest = new SmsSendRequest();
        sendRequest.setRequestId(requestId);
        sendRequest.setApiCode(task.getApiCode());
        sendRequest.setPhone(decryptedPhone);
        sendRequest.setTemplateKey(template.getKeyName());
        sendRequest.setTemplateId(template.getEngineTemplateId());
        sendRequest.setContent(content);
        sendRequest.setCompId(parseCompId(task.getApiCode()));
        sendRequest.setAreaProvince(smsCase.getProvince());
        sendRequest.setAreaCity(smsCase.getRegLocation());
        sendRequest.setTelOperatorType(smsCase.getTelOpt());

        SmsSendResponse sendResponse;
        try {
            sendResponse = smsEngineService.sendSms(sendRequest);
        } catch (RetryableException e) {
            String retryMsg = String.format("首次触达发送短信重试耗尽仍失败，caseId: %s, requestId: %s", smsCase.getId(), requestId);
            alarmApiClient.sendAlarm(retryMsg + " " + e.getMessage(), "首次触达发送异常", AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
            sendResponse = new SmsSendResponse();
            sendResponse.setSuccess(false);
            sendResponse.setErrorMessage(e.getMessage());
        }

        int sendStatus = (sendResponse != null && Boolean.TRUE.equals(sendResponse.getSuccess()))
                ? SendStatusEnum.SEND_SUCCESS.getCode() : SendStatusEnum.SEND_FAILED.getCode();
        updateMessageSendResult(message.getId(), sendStatus,
                sendResponse != null ? sendResponse.getSendResult() : null, LocalDateTime.now());

        if (sendResponse == null || Boolean.FALSE.equals(sendResponse.getSuccess())) {
            session.setStatus(SessionStatusEnum.SEND_FAILED.getCode());
            session.setUpdateTime(LocalDateTime.now());
            sessionMapper.updateById(session);
        }
        updateCaseStatus(smsCase.getId(), CaseStatusEnum.PROCESS_COMPLETED.getCode());
    }

    /**
     * 首次触达时创建会话并落库，供后续用户回复接口按 session 查询使用；仅新增，不查已有。
     */
    private SmsSession createSession(SmsTask task, SmsCase smsCase, String requestId) {
        LocalDateTime now = LocalDateTime.now();
        SmsSession session = new SmsSession();
        session.setTaskId(task.getId());
        session.setCaseId(smsCase.getId());
        session.setApiCode(task.getApiCode());
        session.setPhone(smsCase.getPhone());
        session.setCaseNo(smsCase.getCaseNo());
        session.setStatus(SessionStatusEnum.PENDING_REPLY.getCode());
        session.setFirstRequestId(requestId);
        session.setLastRequestId(requestId);
        session.setFirstReachTime(now);
        session.setLastInteractionTime(now);
        sessionMapper.insert(session);
        return session;
    }

    private Integer parseCompId(String apiCode) {
        if (apiCode == null || apiCode.isBlank()) {
            return null;
        }
        LambdaQueryWrapper<SmsApiCodeConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SmsApiCodeConfig::getApiCode, apiCode);
        SmsApiCodeConfig config = apiCodeConfigMapper.selectOne(wrapper);
        if (config == null || config.getCid() == null || config.getCid().isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(config.getCid().trim());
        } catch (NumberFormatException e) {
            log.warn("解析 compId 失败，apiCode: {}, cid: {}", apiCode, config.getCid());
            return null;
        }
    }

    private void updateCaseStatus(Long caseId, Integer status) {
        LambdaUpdateWrapper<SmsCase> update = new LambdaUpdateWrapper<>();
        update.eq(SmsCase::getId, caseId).set(SmsCase::getStatus, status);
        caseMapper.update(null, update);
    }

    private void updateMessageSendResult(Long messageId, int sendStatus, String sendResult, LocalDateTime sendTime) {
        if (messageId == null) {
            return;
        }
        UpdateWrapper<SmsMessage> update = new UpdateWrapper<>();
        update.eq("id", messageId)
                .set("send_status", sendStatus)
                .set("send_result", sendResult)
                .set("send_time", sendTime);
        messageMapper.update(null, update);
    }

    /**
     * 根据策略找不到初始模板等导致无法执行时，将任务状态置为执行失败，并发送告警（AlarmApiClient）。
     */
    private void markTaskExecutionFailed(SmsTask task, String reason) {
        task.setStatus(TaskStatusEnum.EXECUTION_FAILED.getCode());
        task.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(task);
        String content = String.format("触达模板异常 taskId: %s 原因: %s 请检查。", task.getId(), reason);
        alarmApiClient.sendAlarm(content, "触达模板异常", AlarmSendCodeEnum.JOB_EXECUTION_ERROR.getCode());
    }
}

package com.br.sms.agentweb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.br.sms.agentcommon.common.enums.CaseStatusEnum;
import com.br.sms.agentcommon.common.enums.EffectiveStatusEnum;
import com.br.sms.agentcommon.common.enums.EncryptModeEnum;
import com.br.sms.agentcommon.common.enums.SmsTaskSourceEnum;
import com.br.sms.agentcommon.common.enums.TaskStatusEnum;
import com.br.sms.agentcommon.common.enums.TaskTypeEnum;
import com.br.sms.agentcommon.entity.SmsCase;
import com.br.sms.agentcommon.entity.SmsStrategy;
import com.br.sms.agentcommon.entity.SmsTask;
import com.br.sms.agentcommon.mapper.SmsCaseMapper;
import com.br.sms.agentcommon.mapper.SmsStrategyMapper;
import com.br.sms.agentcommon.mapper.SmsTaskMapper;
import com.br.sms.agentweb.dto.outbound.OutboundEffectiveStrategyOptionVO;
import com.br.sms.agentweb.dto.outbound.OutboundOpenCaseImportRequest;
import com.br.sms.agentweb.dto.outbound.OutboundOpenCaseItemDTO;
import com.br.sms.agentweb.dto.outbound.OutboundOpenTaskCreateRequest;
import com.br.sms.agentweb.dto.outbound.OutboundOpenTaskCreateResponse;
import com.br.sms.agentweb.dto.outbound.OutboundOpenTaskStatusVO;
import com.br.sms.agentweb.exception.BusinessException;
import com.br.sms.agentweb.service.OutboundOpenApiService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * 外呼开放接口：查有效策略、创建实时任务、查询任务状态、批量导入案件（encrypt=log）。
 */
@Service
@RequiredArgsConstructor
public class OutboundOpenApiServiceImpl implements OutboundOpenApiService {

    private static final Logger log = LoggerFactory.getLogger(OutboundOpenApiServiceImpl.class);

    private static final DateTimeFormatter END_TIME_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SmsStrategyMapper strategyMapper;
    private final SmsTaskMapper taskMapper;
    private final SmsCaseMapper caseMapper;

    @Override
    public List<OutboundEffectiveStrategyOptionVO> listEffectiveStrategies(String apiCode) {
        LambdaQueryWrapper<SmsStrategy> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SmsStrategy::getApiCode, apiCode)
                .eq(SmsStrategy::getIsEffective, EffectiveStatusEnum.ACTIVE.getCode())
                .orderByDesc(SmsStrategy::getUpdateTime);
        List<SmsStrategy> list = strategyMapper.selectList(wrapper);
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        return list.stream()
                .map(s -> new OutboundEffectiveStrategyOptionVO(
                        String.valueOf(s.getId()),
                        s.getStrategyName(),
                        s.getUserType()))
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OutboundOpenTaskCreateResponse createTask(OutboundOpenTaskCreateRequest request) {
        Long strategyId = parseLongId(request.getStrategyId(), "策略ID格式错误");
        String reqApiCode = request.getApiCode().trim();

        LocalDateTime endTime;
        try {
            endTime = LocalDateTime.parse(request.getEndTime().trim(), END_TIME_FORMATTER);
        } catch (DateTimeParseException e) {
            throw new BusinessException("截止时间格式须为 yyyy-MM-dd HH:mm:ss");
        }

        LocalDateTime now = LocalDateTime.now();
        SmsTask task = new SmsTask();
        task.setApiCode(reqApiCode);
        task.setStrategyId(strategyId);
        task.setTaskName(request.getTaskName());
        task.setSource(SmsTaskSourceEnum.OUTBOUND_API.getCode());
        task.setTaskType(TaskTypeEnum.REALTIME.getCode());
        task.setStartTime(now);
        task.setEndTime(endTime);
        task.setStatus(TaskStatusEnum.NOT_STARTED.getCode());
        task.setTotalCases(0L);
        task.setCreateEn(SmsTaskSourceEnum.OUTBOUND_API.getLabel());
        task.setUpdateEn(SmsTaskSourceEnum.OUTBOUND_API.getLabel());
        task.setCreateTime(now);
        task.setUpdateTime(now);

        taskMapper.insert(task);
        log.warn("[outbound] POST /tasks created taskId={} apiCode={} strategyId={}", task.getId(), reqApiCode, strategyId);

        return new OutboundOpenTaskCreateResponse(
                String.valueOf(task.getId()),
                reqApiCode,
                request.getTaskName());
    }

    @Override
    public OutboundOpenTaskStatusVO getTaskStatus(String taskId, String apiCode) {
        Long id;
        try {
            id = Long.parseLong(taskId.trim());
        } catch (NumberFormatException e) {
            throw new BusinessException("taskId格式错误");
        }

        SmsTask task = taskMapper.selectById(id);
        if (task == null) {
            log.warn("[outbound] GET /tasks/status taskId={} notFound", taskId);
            return new OutboundOpenTaskStatusVO(taskId, null, false, "任务不存在");
        }

        Integer status = task.getStatus();
        boolean available = TaskStatusEnum.NOT_STARTED.getCode().equals(status)
                || TaskStatusEnum.RUNNING.getCode().equals(status);
        String message = buildOutboundTaskStatusMessage(status);
        log.warn("[outbound] GET /tasks/status taskId={} taskStatus={}", taskId, status);
        return new OutboundOpenTaskStatusVO(taskId, status, available, message);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void importCases(OutboundOpenCaseImportRequest request) {
        Long taskId = parseLongId(request.getTaskId(), "taskId格式错误");
        SmsTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException("任务不存在");
        }

        String apiCode = task.getApiCode();
        String encryptLog = EncryptModeEnum.LOG.getCode();
        LocalDateTime now = LocalDateTime.now();

        List<OutboundOpenCaseItemDTO> caseList = request.getCaseList();
        List<SmsCase> rows = new ArrayList<>(caseList.size());
        for (OutboundOpenCaseItemDTO item : caseList) {
            String requestId = item.getRequestId().trim();

            SmsCase c = new SmsCase();
            c.setApiCode(apiCode);
            c.setTaskId(taskId);
            c.setRequestId(requestId);
            c.setEncrypt(encryptLog);
            c.setCaseNo(StringUtils.hasText(item.getCaseNo()) ? item.getCaseNo().trim() : null);
            c.setPhone(item.getPhone().trim());
            c.setOrgPhone(item.getOrgPhone().trim());
            c.setTelOpt(operatorNameToCode(item.getTelOpt()));
            c.setTelOptName(item.getTelOpt() != null ? item.getTelOpt().trim() : null);
            c.setProvince(item.getProvince().trim());
            c.setRegLocation(item.getRegLocation().trim());
            c.setCallSummary(item.getCallSummary());
            c.setVariables(item.getVariables());
            c.setStatus(CaseStatusEnum.PENDING.getCode());
            c.setCreateEn(SmsTaskSourceEnum.OUTBOUND_API.getLabel());
            c.setUpdateEn(SmsTaskSourceEnum.OUTBOUND_API.getLabel());
            c.setCreateTime(now);
            c.setUpdateTime(now);
            rows.add(c);
        }

        int affectedRows = 0;
        if (!rows.isEmpty()) {
            affectedRows = caseMapper.insertBatchIgnore(rows);
        }
        refreshTaskTotalCasesForOutbound(taskId);

        log.warn("[outbound] POST /cases taskId={} requestSize={} insertBatchIgnoreAffectedRows={}",
                taskId, caseList.size(), affectedRows);
    }

    private void refreshTaskTotalCasesForOutbound(Long taskId) {
        LambdaQueryWrapper<SmsCase> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SmsCase::getTaskId, taskId);
        Long count = caseMapper.selectCount(wrapper);

        SmsTask task = taskMapper.selectById(taskId);
        if (task != null) {
            task.setTotalCases(count);
            task.setUpdateEn(SmsTaskSourceEnum.OUTBOUND_API.getLabel());
            task.setUpdateTime(LocalDateTime.now());
            taskMapper.updateById(task);
        }
    }

    private static Long parseLongId(String raw, String errorMessage) {
        if (!StringUtils.hasText(raw)) {
            throw new BusinessException(errorMessage);
        }
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            throw new BusinessException(errorMessage);
        }
    }

    private static String buildOutboundTaskStatusMessage(Integer status) {
        if (status == null) {
            return "未知状态";
        }
        if (TaskStatusEnum.COMPLETED.getCode().equals(status)) {
            return "任务已结束";
        }
        TaskStatusEnum en = TaskStatusEnum.getByCode(status);
        return en != null ? en.getDesc() : "未知状态";
    }

    private static Integer operatorNameToCode(String name) {
        if (name == null || name.isBlank()) {
            return 0;
        }
        return switch (name.trim()) {
            case "移动" -> 1;
            case "联通" -> 2;
            case "电信" -> 3;
            default -> 0;
        };
    }
}

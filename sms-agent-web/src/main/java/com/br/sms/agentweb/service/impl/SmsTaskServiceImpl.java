package com.br.sms.agentweb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.br.sms.agentcommon.common.PageResult;
import com.br.sms.agentcommon.common.enums.CaseStatusEnum;
import com.br.sms.agentcommon.common.enums.EncryptModeEnum;
import com.br.sms.agentcommon.common.enums.SendStatusEnum;
import com.br.sms.agentcommon.common.enums.SessionStatusEnum;
import com.br.sms.agentcommon.common.enums.MessageRoundEnum;
import com.br.sms.agentcommon.common.enums.MessageTypeEnum;
import com.br.sms.agentcommon.common.enums.TaskTypeEnum;
import com.br.sms.agentcommon.common.enums.SmsTaskSourceEnum;
import com.br.sms.agentcommon.common.enums.TaskStatusEnum;
import com.br.sms.agentcommon.common.enums.ThreadPoolNameEnum;
import com.br.sms.agentcommon.entity.SmsAgentConfig;
import com.br.sms.agentcommon.entity.SmsCase;
import com.br.sms.agentcommon.entity.SmsMessage;
import com.br.sms.agentcommon.entity.SmsSession;
import com.br.sms.agentcommon.entity.SmsStrategy;
import com.br.sms.agentcommon.entity.SmsTask;
import com.br.sms.agentcommon.entity.SmsTemplate;
import com.br.sms.agentcommon.entity.SmsTemplateTagBinding;
import com.br.sms.agentcommon.dto.CaseSessionJoinDTO;
import com.br.sms.agentcommon.dto.SessionInteractionRoundDTO;
import com.br.sms.agentcommon.dto.SmsTaskListQueryParam;
import com.br.sms.agentcommon.mapper.SmsAgentConfigMapper;
import com.br.sms.agentcommon.mapper.SmsCaseMapper;
import com.br.sms.agentcommon.mapper.SmsMessageMapper;
import com.br.sms.agentcommon.mapper.SmsSessionMapper;
import com.br.sms.agentcommon.mapper.SmsStrategyMapper;
import com.br.sms.agentcommon.mapper.SmsTaskMapper;
import com.br.sms.agentcommon.mapper.SmsTemplateMapper;
import com.br.sms.agentcommon.mapper.SmsTemplateTagBindingMapper;
import com.br.sms.agentcommon.service.ConversationSummaryService;
import com.br.sms.agentcommon.aop.RetryableException;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.util.PageUtil;
import com.br.sms.agentcommon.util.JsonUtil;
import com.br.sms.agentcommon.util.PhoneUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.middleheaven.tpdynamicmetric.executor.TpDynamicExecutor;
import com.middleheaven.tpdynamicmetric.executor.TpDynamicExecutorFactory;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import com.br.sms.agentweb.dto.CaseImportDTO;
import com.br.sms.agentweb.dto.CaseListQueryDTO;
import com.br.sms.agentweb.dto.CaseListVO;
import com.br.sms.agentweb.dto.CaseVariablesVO;
import com.br.sms.agentweb.dto.SmsTaskCreateDTO;
import com.br.sms.agentweb.dto.SmsTaskQueryDTO;
import com.br.sms.agentweb.dto.SmsTaskStatisticsVO;
import com.br.sms.agentweb.dto.SmsTaskVO;
import com.br.sms.agentweb.exception.BusinessException;
import com.br.sms.agentweb.provider.PhoneLocationApiClient;
import com.br.sms.agentweb.service.SmsTaskService;
import com.br.sms.agentweb.util.AuditUserNames;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * 短信任务服务实现类
 * 
 * @author Generated
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsTaskServiceImpl implements SmsTaskService {

    private final SmsTaskMapper taskMapper;
    private final SmsCaseMapper caseMapper;
    private final SmsSessionMapper sessionMapper;
    private final SmsMessageMapper messageMapper;
    private final SmsStrategyMapper strategyMapper;
    private final SmsAgentConfigMapper agentConfigMapper;
    private final SmsTemplateTagBindingMapper templateTagBindingMapper;
    private final SmsTemplateMapper templateMapper;
    private final ConversationSummaryService conversationSummaryService;

    @Autowired(required = false)
    private AlarmApiClient alarmClient;

    private static final Pattern BODY_VARIABLE_PATTERN = Pattern.compile("\\$\\{([^}]+)}");
    /** 单次导入最大行数 */
    private static final int MAX_IMPORT_ROWS = 50000;
    /** 批量插入每批条数 */
    private static final int IMPORT_BATCH_SIZE = 600;
    /** 与库内已有案件去重比对时，case_no / phone 分批 IN 查询每批条数 */
    private static final int EXISTING_CASE_DEDUP_IN_CHUNK_SIZE = 500;

    @Override
    public PageResult<SmsTaskVO> list(SmsTaskQueryDTO queryDTO) {
        Page<SmsTask> page = PageUtil.createPage(queryDTO.getCurrent(), queryDTO.getSize());
        SmsTaskListQueryParam queryParam = new SmsTaskListQueryParam();
        BeanUtils.copyProperties(queryDTO, queryParam);
        if (queryParam.getCreateTimeEnd() != null) {
            queryParam.setCreateTimeEnd(queryParam.getCreateTimeEnd().plusDays(1).toLocalDate().atStartOfDay());
        }
        if (queryParam.getEndTimeEnd() != null) {
            queryParam.setEndTimeEnd(queryParam.getEndTimeEnd().plusDays(1).toLocalDate().atStartOfDay());
        }

        IPage<SmsTask> result = taskMapper.selectTaskPage(page, queryParam);
        List<SmsTaskVO> voList = result.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());
        fillSuccessCaseCount(voList);
        return new PageResult<>(voList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public SmsTaskVO getById(Long taskId) {
        SmsTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException("任务不存在");
        }
        return convertToDetailVO(task);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SmsTaskVO create(SmsTaskCreateDTO createDTO) {
        if (createDTO == null) {
            throw new BusinessException("任务参数dto为空");
        }
        normalizeTaskStartTime(createDTO);
        SmsTask task = new SmsTask();
        BeanUtils.copyProperties(createDTO, task);
        task.setSource(SmsTaskSourceEnum.SMS_AGENT.getCode());
        task.setStatus(TaskStatusEnum.NOT_STARTED.getCode()); // 未启动
        String auditEn = AuditUserNames.getUserName();
        task.setCreateEn(auditEn);
        task.setUpdateEn(auditEn);
        task.setCreateTime(LocalDateTime.now());
        task.setUpdateTime(LocalDateTime.now());
        taskMapper.insert(task);
        return convertToVO(task);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SmsTaskVO update(Long taskId, SmsTaskCreateDTO updateDTO) {
        SmsTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException("任务不存在");
        }
        if (updateDTO == null) {
            throw new BusinessException("任务参数dto为空");
        }
        normalizeTaskStartTime(updateDTO);
        BeanUtils.copyProperties(updateDTO, task, "id", "status", "totalCases", "source");
        task.setStatus(TaskStatusEnum.NOT_STARTED.getCode()); // 修改保存后置为未启动
        task.setUpdateEn(AuditUserNames.getUserName());
        task.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(task);
        return convertToVO(task);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long taskId) {
        taskMapper.deleteById(taskId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SmsTaskVO copy(Long taskId) {
        SmsTask original = taskMapper.selectById(taskId);
        if (original == null) {
            throw new BusinessException("任务不存在");
        }
        
        SmsTask newTask = new SmsTask();
        BeanUtils.copyProperties(original, newTask, "id");
        newTask.setTaskName(original.getTaskName() + "_副本");
        newTask.setStatus(TaskStatusEnum.NOT_STARTED.getCode());
        newTask.setTotalCases(0L);
        String auditEn = AuditUserNames.getUserName();
        newTask.setCreateEn(auditEn);
        newTask.setUpdateEn(auditEn);
        newTask.setCreateTime(LocalDateTime.now());
        newTask.setUpdateTime(LocalDateTime.now());
        
        taskMapper.insert(newTask);
        
        return convertToVO(newTask);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void end(Long taskId) {
        SmsTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException("任务不存在");
        }
        
        task.setStatus(TaskStatusEnum.COMPLETED.getCode());
        task.setUpdateEn(AuditUserNames.getUserName());
        task.setUpdateTime(LocalDateTime.now());
        taskMapper.updateById(task);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void importCase(CaseImportDTO importDTO) {
        SmsCase smsCase = new SmsCase();
        BeanUtils.copyProperties(importDTO, smsCase);
        smsCase.setStatus(CaseStatusEnum.PENDING.getCode());
        String auditEn = AuditUserNames.getUserName();
        smsCase.setCreateEn(auditEn);
        smsCase.setUpdateEn(auditEn);
        smsCase.setCreateTime(LocalDateTime.now());
        smsCase.setUpdateTime(LocalDateTime.now());
        
        caseMapper.insert(smsCase);
        
        // 更新任务总案件数
        updateTaskTotalCases(importDTO.getTaskId());
    }

    private static final String MSG_HEADER_MODIFIED = "模板文件表头被修改，请重新下载模板";
    private static final String MSG_MAX_ROWS = "单次最多支持导入 50000 条数据";
    private static final int LOCATION_BATCH_SIZE = 5;

    private final PhoneLocationApiClient phoneLocationApiClient;
    private final TpDynamicExecutor threadPool = TpDynamicExecutorFactory.getThreadPool(ThreadPoolNameEnum.CASE_IMPORT_LOCATION.getName(), 50, 50);;

    @Override
    public void batchImportCases(Long taskId, String apiCode, String encrypt, MultipartFile file) {
        SmsTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException("任务不存在");
        }
        Integer taskStatus = task.getStatus();
        boolean canImport = TaskStatusEnum.NOT_STARTED.getCode().equals(taskStatus)
                || TaskStatusEnum.RUNNING.getCode().equals(taskStatus);
        if (!canImport) {
            throw new BusinessException("任务状态为未启动或者运行中才能导入");
        }

        List<String> expectedHeaders = getImportTemplateVariableNames(taskId);
        final List<SmsCase> batch = new ArrayList<>(IMPORT_BATCH_SIZE);
        final LocalDateTime now = LocalDateTime.now();
        final String auditEn = AuditUserNames.getUserName();
        final DataFormatter dataFormatter = new DataFormatter();

        List<CompletableFuture<Void>> futures = new ArrayList<>();
        try (InputStream inputStream = file.getInputStream();
             XSSFWorkbook workbook = new XSSFWorkbook(inputStream)) {
            Sheet sheet = workbook.getSheetAt(0);
            Row headerRow = sheet.getRow(0);
            if (headerRow == null) {
                throw new BusinessException(MSG_HEADER_MODIFIED);
            }
            // 1. 校验表头：顺序与字段名与模板一致
            int colCount = headerRow.getLastCellNum();
            if (colCount < 0 || colCount != expectedHeaders.size()) {
                throw new BusinessException(MSG_HEADER_MODIFIED);
            }
            for (int i = 0; i < expectedHeaders.size(); i++) {
                String expected = expectedHeaders.get(i) != null ? expectedHeaders.get(i).trim() : "";
                String actual = getCellStr(headerRow.getCell(i), dataFormatter);
                if (!expected.equals(actual)) {
                    throw new BusinessException(MSG_HEADER_MODIFIED);
                }
            }
            // 2. 校验数据行数不超过 MAX_IMPORT_ROWS
            int lastRowNum = sheet.getLastRowNum();
            if (lastRowNum > MAX_IMPORT_ROWS) {
                throw new BusinessException(MSG_MAX_ROWS);
            }
            Set<String> seenCaseNosInImport = new HashSet<>();
            Set<String> seenPhonesInImport = new HashSet<>();
            // 3. 逐行处理：caseNo/phone 任为空则跳过；整行转 JSON 入 variables；每 100 行批量插入
            for (int r = 1; r <= lastRowNum; r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                String caseNo = getCellStr(row.getCell(0), dataFormatter);
                String phone = getCellStr(row.getCell(1), dataFormatter);
                if (phone == null || phone.isBlank()) {
                    phone = "";
                }
                boolean caseNoOrPhoneEmpty = (caseNo == null || caseNo.isBlank()) || (phone == null || phone.isBlank());
                Map<String, Object> variablesMap = new LinkedHashMap<>();
                for (int i = 0; i < expectedHeaders.size(); i++) {
                    String key = expectedHeaders.get(i) != null ? expectedHeaders.get(i).trim() : "";
                    if ("caseNo".equals(key) || "phone".equals(key)) {
                        continue;
                    }
                    String val = getCellStr(row.getCell(i), dataFormatter);
                    variablesMap.put(key, val != null ? val : "");
                }
                String variables = JsonUtil.toJson(variablesMap);

                SmsCase smsCase = new SmsCase();
                smsCase.setTaskId(taskId);
                smsCase.setApiCode(apiCode);
                smsCase.setEncrypt(encrypt);
                smsCase.setCaseNo(caseNo != null ? caseNo.trim() : "");
                smsCase.setPhone(phone.trim());
                smsCase.setVariables(variables);
                smsCase.setStatus(caseNoOrPhoneEmpty ? CaseStatusEnum.DATA_EXCEPTION.getCode() : CaseStatusEnum.PENDING.getCode());
                smsCase.setCreateEn(auditEn);
                smsCase.setUpdateEn(auditEn);
                smsCase.setCreateTime(now);
                smsCase.setUpdateTime(now);
                if (!caseNoOrPhoneEmpty) {
                    String cn = smsCase.getCaseNo();
                    String ph = smsCase.getPhone();
                    boolean dupInImport = (!cn.isBlank() && seenCaseNosInImport.contains(cn))
                            || (!ph.isBlank() && seenPhonesInImport.contains(ph));
                    if (dupInImport) {
                        smsCase.setStatus(CaseStatusEnum.DUPLICATE_DATA.getCode());
                    }
                    if (!cn.isBlank()) {
                        seenCaseNosInImport.add(cn);
                    }
                    if (!ph.isBlank()) {
                        seenPhonesInImport.add(ph);
                    }
                }
                batch.add(smsCase);

                // 每 5 个手机号提交到线程池调用归属地接口并回填（传副本避免主线程继续 add 导致 ConcurrentModificationException）
                if (batch.size() >= LOCATION_BATCH_SIZE) {
                    int from = batch.size() - LOCATION_BATCH_SIZE;
                    List<SmsCase> sub = new ArrayList<>(batch.subList(from, batch.size()));
                    futures.add(CompletableFuture.runAsync(() -> fillLocationForBatch(apiCode, sub),  threadPool));
                }
            }
            // 最后不足 5 条的案件提交到线程池补查归属地
            if (!batch.isEmpty() && batch.size() % LOCATION_BATCH_SIZE != 0) {
                int from = batch.size() - batch.size() % LOCATION_BATCH_SIZE;
                List<SmsCase> sub = new ArrayList<>(batch.subList(from, batch.size()));
                futures.add(CompletableFuture.runAsync(() -> fillLocationForBatch(apiCode, sub),  threadPool));
            }
        } catch (Exception e) {
            AlarmApiClient.logErrorAndAlarm(log, alarmClient, "读取Excel文件失败", "案件导入异常",
                    AlarmSendCodeEnum.WEB_OPERATION_ERROR.getCode(), e);
            throw new BusinessException("读取Excel文件失败: " + e.getMessage());
        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        // plain 导入：入库前改为 log，手机号按 log（BrCipherMaker）加密（归属地任务已按明文跑完）
        if (EncryptModeEnum.PLAIN.getCode().equalsIgnoreCase(encrypt)) {
            String encryptLog = EncryptModeEnum.LOG.getCode();
            for (SmsCase smsCase : batch) {
                smsCase.setEncrypt(encryptLog);
                if (smsCase.getPhone() != null && !smsCase.getPhone().isBlank()) {
                    smsCase.setPhone(PhoneUtil.getEncryptedPhone(smsCase.getPhone(), encryptLog));
                }
            }
        }

        markBatchCasesDuplicateAgainstExistingInDb(taskId, batch);

        // 所有 Excel 数据收集完后，按每 100 条批量插入
        for (int i = 0; i < batch.size(); i += IMPORT_BATCH_SIZE) {
            int to = Math.min(i + IMPORT_BATCH_SIZE, batch.size());
            caseMapper.insertBatch(new ArrayList<>(batch.subList(i, to)));
        }

        updateTaskTotalCases(taskId);
    }

    /**
     * 从当前导入 batch 中收集待处理行的案件编号、手机号，按 {@link #EXISTING_CASE_DEDUP_IN_CHUNK_SIZE} 分批
     * 对库表 taskId 做 IN 查询，命中则标为数据重复。
     */
    private void markBatchCasesDuplicateAgainstExistingInDb(Long taskId, List<SmsCase> batch) {
        if (batch == null || taskId == null) {
            return;
        }
        Long existingCount = caseMapper.selectCount(new LambdaQueryWrapper<SmsCase>()
                .eq(SmsCase::getTaskId, taskId));
        if (existingCount == null || existingCount <= 0) {
            return;
        }
        Set<String> pendingCaseNos = new HashSet<>();
        Set<String> pendingPhones = new HashSet<>();
        for (SmsCase c : batch) {
            if (!CaseStatusEnum.PENDING.getCode().equals(c.getStatus())) {
                continue;
            }
            if (c.getCaseNo() != null && !c.getCaseNo().isBlank()) {
                pendingCaseNos.add(c.getCaseNo().trim());
            }
            if (c.getPhone() != null && !c.getPhone().isBlank()) {
                pendingPhones.add(c.getPhone().trim());
            }
        }
        if (pendingCaseNos.isEmpty() && pendingPhones.isEmpty()) {
            return;
        }
        Set<String> dbHitCaseNos = new HashSet<>();
        if (!pendingCaseNos.isEmpty()) {
            List<String> caseNoList = new ArrayList<>(pendingCaseNos);
            for (int i = 0; i < caseNoList.size(); i += EXISTING_CASE_DEDUP_IN_CHUNK_SIZE) {
                int to = Math.min(i + EXISTING_CASE_DEDUP_IN_CHUNK_SIZE, caseNoList.size());
                List<String> chunk = caseNoList.subList(i, to);
                List<SmsCase> rows = caseMapper.selectList(new LambdaQueryWrapper<SmsCase>()
                        .select(SmsCase::getCaseNo)
                        .eq(SmsCase::getTaskId, taskId)
                        .in(SmsCase::getCaseNo, chunk));
                if (rows != null) {
                    for (SmsCase r : rows) {
                        if (r.getCaseNo() != null && !r.getCaseNo().isBlank()) {
                            dbHitCaseNos.add(r.getCaseNo().trim());
                        }
                    }
                }
            }
        }
        Set<String> dbHitPhones = new HashSet<>();
        if (!pendingPhones.isEmpty()) {
            List<String> phoneList = new ArrayList<>(pendingPhones);
            for (int i = 0; i < phoneList.size(); i += EXISTING_CASE_DEDUP_IN_CHUNK_SIZE) {
                int to = Math.min(i + EXISTING_CASE_DEDUP_IN_CHUNK_SIZE, phoneList.size());
                List<String> chunk = phoneList.subList(i, to);
                List<SmsCase> rows = caseMapper.selectList(new LambdaQueryWrapper<SmsCase>()
                        .select(SmsCase::getPhone)
                        .eq(SmsCase::getTaskId, taskId)
                        .in(SmsCase::getPhone, chunk));
                if (rows != null) {
                    for (SmsCase r : rows) {
                        if (r.getPhone() != null && !r.getPhone().isBlank()) {
                            dbHitPhones.add(r.getPhone().trim());
                        }
                    }
                }
            }
        }
        for (SmsCase smsCase : batch) {
            if (!CaseStatusEnum.PENDING.getCode().equals(smsCase.getStatus())) {
                continue;
            }
            boolean hitDb = false;
            if (smsCase.getCaseNo() != null && !smsCase.getCaseNo().isBlank()
                    && dbHitCaseNos.contains(smsCase.getCaseNo().trim())) {
                hitDb = true;
            }
            if (!hitDb && smsCase.getPhone() != null && !smsCase.getPhone().isBlank()
                    && dbHitPhones.contains(smsCase.getPhone().trim())) {
                hitDb = true;
            }
            if (hitDb) {
                smsCase.setStatus(CaseStatusEnum.DUPLICATE_DATA.getCode());
            }
        }
    }

    /**
     * 调用归属地批量接口，回填 SmsCase 的运营商、省份、归属地；失败仅打日志不抛异常。
     */
    private void fillLocationForBatch(String apiCode, List<SmsCase> cases) {
        if (cases == null || cases.isEmpty()) {
            return;
        }
        List<String> decryptedPhones = new ArrayList<>();
        Map<String, String> phoneToDecrypted = new LinkedHashMap<>();
        for (SmsCase c : cases) {
            if (c.getPhone() == null || c.getPhone().isBlank()) {
                c.setStatus(CaseStatusEnum.DATA_EXCEPTION.getCode());
                continue;
            }
            if (CaseStatusEnum.DUPLICATE_DATA.getCode().equals(c.getStatus())) {
                continue;
            }
            String dec = PhoneUtil.getDecryptedPhone(c.getPhone(), c.getEncrypt());
            if (dec == null || dec.isBlank()) {
                c.setStatus(CaseStatusEnum.DATA_EXCEPTION.getCode());
                continue;
            }
            if (!PhoneUtil.isMainlandChinaMobile(dec)) {
                c.setStatus(CaseStatusEnum.DATA_EXCEPTION.getCode());
                continue;
            }
            decryptedPhones.add(dec);
            phoneToDecrypted.put(c.getPhone(), dec);
        }
        if (decryptedPhones == null || decryptedPhones.isEmpty()) {
            return;
        }
        String phoneList = String.join(",", decryptedPhones);
        if (phoneList.isBlank()) {
            return;
        }
        String body;
        try {
            body = phoneLocationApiClient.fetchLocationBatch(apiCode, phoneList);
        } catch (RetryableException e) {
            AlarmApiClient.logErrorAndAlarm(log, alarmClient, "归属地批量查询重试耗尽仍失败，apiCode: {}, error: {}",
                    "归属地查询异常", AlarmSendCodeEnum.THIRD_PARTY_API_ERROR.getCode(), apiCode, e.getMessage(), e);
            return;
        } catch (Exception e) {
            AlarmApiClient.logErrorAndAlarm(log, alarmClient, "归属地批量查询失败, apiCode={}, phoneList={}",
                    "归属地查询异常", AlarmSendCodeEnum.THIRD_PARTY_API_ERROR.getCode(), apiCode, phoneList, e);
            return;
        }
        if (body == null || body.isBlank()) {
            return;
        }
        try {
            Map<String, Object> root = JsonUtil.fromJson(body, new TypeReference<Map<String, Object>>() {});
            if (root == null || !"000000".equals(root.get("code"))) {
                return;
            }
            Object dataObj = root.get("data");
            if (!(dataObj instanceof Map)) {
                return;
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) dataObj;
            for (SmsCase c : cases) {
                if (CaseStatusEnum.DUPLICATE_DATA.getCode().equals(c.getStatus())) {
                    continue;
                }
                String phone = c.getPhone();
                if (phone == null) {
                    continue;
                }
                String decryptedPhone = phoneToDecrypted.get(phone);
                if (decryptedPhone == null) {
                    continue;
                }
                Object locObj = data.get(decryptedPhone);
                if (!(locObj instanceof Map)) {
                    continue;
                }
                @SuppressWarnings("unchecked")
                Map<String, Object> loc = (Map<String, Object>) locObj;
                String operator = getStr(loc, "phoneOperator");
                String province = getStr(loc, "phoneLocationProvince");
                String city = getStr(loc, "phoneLocationCity");
                c.setTelOptName(operator);
                c.setProvince(province);
                c.setRegLocation(province != null && city != null ? province + city : (city != null ? city : province));
                c.setTelOpt(operatorToCode(operator));
            }
        } catch (Exception e) {
            AlarmApiClient.logErrorAndAlarm(log, alarmClient, "归属地批量响应解析失败, apiCode={}, phoneList={}",
                    "归属地响应解析异常", AlarmSendCodeEnum.THIRD_PARTY_API_ERROR.getCode(), apiCode, phoneList, e);
        }
    }

    private static String getStr(Map<String, Object> map, String key) {
        Object v = map.get(key);
        return v == null ? null : v.toString().trim();
    }

    /** 运营商名称转码：移动=1，联通=2，电信=3，其他=0 */
    private static Integer operatorToCode(String name) {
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

    private static String getCellStr(Cell cell, DataFormatter formatter) {
        if (cell == null) {
            return null;
        }
        if (cell.getCellType() == CellType.BLANK) {
            return "";
        }
        String s = formatter.formatCellValue(cell);
        return s == null ? "" : s.trim();
    }

    /**
     * 为任务列表 VO 批量填充成功触达数（调用 countSuccessReachByTaskId）。
     */
    private void fillSuccessCaseCount(List<SmsTaskVO> voList) {
        if (voList == null) {
            return;
        }
        for (SmsTaskVO vo : voList) {
            vo.setSuccessCaseCount(countSuccessReachByTaskId(vo.getId()));
        }
    }

    /**
     * 按任务统计成功触达数：sms_message 表 task_id + message_type=1 + round=1 + send_status=2(触达成功) 的 count。
     * taskId 为 null 时返回 0。
     */
    private Long countSuccessReachByTaskId(Long taskId) {
        if (taskId == null) {
            return 0L;
        }
        LambdaQueryWrapper<SmsMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SmsMessage::getTaskId, taskId)
                .eq(SmsMessage::getMessageType, MessageTypeEnum.SEND.getCode())
                .eq(SmsMessage::getRound, MessageRoundEnum.FIRST.getCode())
                .eq(SmsMessage::getSendStatus, SendStatusEnum.REACH_SUCCESS.getCode());
        Long count = messageMapper.selectCount(wrapper);
        return count != null ? count : 0L;
    }

    @Override
    public SmsTaskStatisticsVO getTaskStatistics(Long taskId) {
        // 1、查询任务表获取任务详情
        SmsTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException("任务不存在");
        }
        SmsTaskStatisticsVO vo = new SmsTaskStatisticsVO();
        vo.setTotalCases(task.getTotalCases());
        vo.setTaskDetail(convertToDetailVO(task));

        // 2、查询消息表：task_id + message_type=1(发送) + round=1 + send_status=2(触达成功)，求 count 作为成功触达数
        Long successCaseCount = countSuccessReachByTaskId(taskId);
        vo.setSuccessCaseCount(successCaseCount);

        // 3、触达成功率 = 成功的数量 / 总案件数
        Long totalCases = task.getTotalCases();
        if (totalCases != null && totalCases > 0) {
            vo.setReachSuccessRate(BigDecimal.valueOf(successCaseCount).divide(BigDecimal.valueOf(totalCases), 4, RoundingMode.HALF_UP));
        }

        // 4、查询消息表：task_id + round=1 + message_type=2(接收)，按 request_id 去重求 count
        Long sessionCount = messageMapper.countDistinctRequestIdByTaskIdAndRoundAndMessageType(
                taskId, MessageRoundEnum.FIRST.getCode(), MessageTypeEnum.RECEIVE.getCode());
        vo.setSessionInteractingEndedCount(sessionCount != null ? sessionCount : 0L);

        // 5、查询消息表，计算消息类型为发送(1)且 send_status=2(触达成功) 的数量
        LambdaQueryWrapper<SmsMessage> messageWrapper = new LambdaQueryWrapper<>();
        messageWrapper.eq(SmsMessage::getTaskId, taskId)
                .eq(SmsMessage::getMessageType, MessageTypeEnum.SEND.getCode())
                .eq(SmsMessage::getSendStatus, SendStatusEnum.REACH_SUCCESS.getCode());
        Long sendMessageCount = messageMapper.selectCount(messageWrapper);
        vo.setSendMessageCount(sendMessageCount);

        return vo;
    }

    @Override
    public PageResult<CaseListVO> listCases(Long taskId, CaseListQueryDTO queryDTO) {
        if (queryDTO == null) {
            queryDTO = new CaseListQueryDTO();
        }
        Page<CaseSessionJoinDTO> page = PageUtil.createPage(queryDTO.getCurrent(), queryDTO.getSize());
        IPage<CaseSessionJoinDTO> result = caseMapper.selectCaseWithSessionPage(
                page, taskId,
                StringUtils.hasText(queryDTO.getPhone()) ? queryDTO.getPhone() : null,
                StringUtils.hasText(queryDTO.getCaseNo()) ? queryDTO.getCaseNo() : null,
                queryDTO.getStatus());
        List<CaseSessionJoinDTO> records = result.getRecords();
        List<Long> sessionIds = records.stream()
                .map(CaseSessionJoinDTO::getSessionId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (!sessionIds.isEmpty()) {
            Map<Long, Integer> roundsMap = caseMapper.selectInteractionRoundsBySessionIds(sessionIds).stream()
                    .collect(Collectors.toMap(SessionInteractionRoundDTO::getSessionId,
                            dto -> dto.getInteractionRounds() == null ? 0 : dto.getInteractionRounds()));
            records.forEach(dto -> dto.setInteractionRounds(roundsMap.getOrDefault(dto.getSessionId(), 0)));
        }

        List<CaseListVO> voList = records.stream()
                .map(this::joinDtoToCaseListVO)
                .collect(Collectors.toList());
        return new PageResult<>(voList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    /**
     * 案件+会话联表结果转案件列表 VO：CaseSessionJoinDTO 全部字段映射，手机号脱敏
     */
    private CaseListVO joinDtoToCaseListVO(CaseSessionJoinDTO dto) {
        CaseListVO vo = new CaseListVO();
        vo.setCaseId(dto.getCaseId());
        vo.setApiCode(dto.getApiCode());
        vo.setSessionId(dto.getSessionId());
        vo.setCaseNo(dto.getCaseNo());
        vo.setPhoneMasked(maskPhone(PhoneUtil.getDecryptedPhone(dto.getPhone(),dto.getEncrypt())));
        vo.setEncrypt(dto.getEncrypt());
        vo.setTelOpt(dto.getTelOpt());
        vo.setProvince(dto.getProvince());
        vo.setRegLocation(dto.getRegLocation());
        vo.setStatus(dto.getStatus());
        vo.setInteractionRounds(dto.getInteractionRounds() != null ? dto.getInteractionRounds() : 0);
        vo.setCreateTime(toLocalDateTime(dto.getCaseCreateTime()));
        vo.setFirstReachTime(toLocalDateTime(dto.getFirstReachTime()));
        vo.setLastInteractionTime(toLocalDateTime(dto.getLastInteractionTime()));
        vo.setSessionSummary(dto.getSummary());
        vo.setExtractInfo(dto.getExtract());
        return vo;
    }

    /**
     * Date 转 LocalDateTime（用于 MyBatis Date 与 VO LocalDateTime 的转换）
     */
    private static LocalDateTime toLocalDateTime(Date date) {
        return date == null ? null : date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }

    /**
     * 手机号脱敏：前3位 + **** + 后4位，不足 7 位则整体打星
     */
    private static String maskPhone(String phone) {
        if (phone == null || phone.isEmpty()) {
            return "";
        }
        int len = phone.length();
        if (len >= 7) {
            return phone.substring(0, 3) + "****" + phone.substring(len - 4);
        }
        return "***";
    }

    /**
     * 更新任务总案件数
     */
    private void updateTaskTotalCases(Long taskId) {
        LambdaQueryWrapper<SmsCase> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SmsCase::getTaskId, taskId);
        Long count = caseMapper.selectCount(wrapper);
        
        SmsTask task = taskMapper.selectById(taskId);
        if (task != null) {
            task.setTotalCases(count);
            task.setUpdateEn(AuditUserNames.getUserName());
            task.setUpdateTime(LocalDateTime.now());
            taskMapper.updateById(task);
        }
    }

    /**
     * 转换为VO（基础字段）
     */
    private SmsTaskVO convertToVO(SmsTask task) {
        SmsTaskVO vo = new SmsTaskVO();
        BeanUtils.copyProperties(task, vo);
        vo.setCreator(task.getCreateEn());
        return vo;
    }

    /**
     * 转换为详情VO（含策略名称、关联配置；创建者暂无来源则留空）
     */
    private SmsTaskVO convertToDetailVO(SmsTask task) {
        SmsTaskVO vo = convertToVO(task);
        if (task.getStrategyId() != null) {
            SmsStrategy strategy = strategyMapper.selectById(task.getStrategyId());
            if (strategy != null) {
                vo.setStrategyName(strategy.getStrategyName());
                vo.setStrategyCode(strategy.getStrategyCode());
                if (strategy.getAgentConfigId() != null) {
                    SmsAgentConfig agentConfig = agentConfigMapper.selectById(strategy.getAgentConfigId());
                    if (agentConfig != null && agentConfig.getInitialTemplateId() != null) {
                        Long initialTemplateId = agentConfig.getInitialTemplateId();
                        vo.setReachTemplateId(initialTemplateId);
                        if (StringUtils.hasText(strategy.getApiCode())) {
                            SmsTemplate reachTemplate = templateMapper.selectByApiCodeAndEngineTemplateId(
                                    strategy.getApiCode(), initialTemplateId);
                            if (reachTemplate != null) {
                                vo.setReachTemplateName(reachTemplate.getKeyName());
                            }
                        }
                    }
                }
            }
        }
        return vo;
    }

    @Override
    public void terminateCase(Long taskId, Long caseId) {
        // 先查案件：若案件状态为待启动(0)，则置为手动终止(4)
        SmsCase smsCase = caseMapper.selectById(caseId);
        if (smsCase != null && smsCase.getStatus() != null && smsCase.getStatus().equals(CaseStatusEnum.PENDING.getCode())) {
            smsCase.setStatus(CaseStatusEnum.MANUAL_TERMINATE.getCode());
            smsCase.setUpdateEn(AuditUserNames.getUserName());
            smsCase.setUpdateTime(LocalDateTime.now());
            caseMapper.updateById(smsCase);
            return;
        }
        // 其他情况：查会话，若存在则会话状态置为手动终止(4)
        SmsSession session = sessionMapper.selectOne(new LambdaQueryWrapper<SmsSession>()
                .eq(SmsSession::getTaskId, taskId).eq(SmsSession::getCaseId, caseId));
        if (session != null) {
            session.setStatus(SessionStatusEnum.MANUAL_TERMINATE.getCode());
            session.setUpdateTime(LocalDateTime.now());
            sessionMapper.updateById(session);
            conversationSummaryService.processSessionForTerminate(session);
        }
    }

    @Override
    public CaseVariablesVO getCaseVariables(Long taskId, Long caseId) {
        SmsCase smsCase = caseMapper.selectById(caseId);
        if (smsCase == null) {
            throw new BusinessException("案件信息不存在");
        }
        String decryptedPhone = PhoneUtil.getDecryptedPhone(smsCase.getPhone(), smsCase.getEncrypt());
        Map<String, Object> variablesMap = new LinkedHashMap<>();
        variablesMap.put("caseNo", smsCase.getCaseNo());
        variablesMap.put("phone", maskPhone(decryptedPhone));
        if (StringUtils.hasText(smsCase.getVariables())) {
            Map<String, Object> parsed = JsonUtil.fromJson(smsCase.getVariables(), new TypeReference<Map<String, Object>>() {});
            if (parsed != null) {
                for (Map.Entry<String, Object> e : parsed.entrySet()) {
                    if (!"caseNo".equals(e.getKey()) && !"phone".equals(e.getKey())) {
                        variablesMap.put(e.getKey(), e.getValue());
                    }
                }
            }
        }
        CaseVariablesVO vo = new CaseVariablesVO();
        vo.setVariables(JsonUtil.toJson(variablesMap));
        return vo;
    }

    @Override
    public List<String> getImportTemplateVariableNames(Long taskId) {
        SmsTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BusinessException("任务不存在");
        }
        if (task.getStrategyId() == null) {
            throw new BusinessException("任务未关联策略");
        }
        SmsStrategy strategy = strategyMapper.selectById(task.getStrategyId());
        if (strategy == null) {
            throw new BusinessException("策略不存在");
        }
        if (strategy.getAgentConfigId() == null) {
            throw new BusinessException("策略未关联Agent编排配置");
        }
        List<Long> engineTemplateIdList = new ArrayList<>();
        SmsAgentConfig agentConfig = agentConfigMapper.selectById(strategy.getAgentConfigId());
        if (agentConfig == null) {
            throw new BusinessException("Agent编排配置不存在");
        }
        if (agentConfig.getInitialTemplateId() == null) {
            throw new BusinessException("Agent编排配置未设置初始激活模板");
        }
        String apiCode = strategy.getApiCode();
        SmsTemplate initialTemplate = templateMapper.selectByApiCodeAndEngineTemplateId(apiCode, agentConfig.getInitialTemplateId());
        if (initialTemplate == null) {
            throw new BusinessException("初始激活模板不存在");
        }
        engineTemplateIdList.add(agentConfig.getInitialTemplateId());
        List<SmsTemplateTagBinding> bindings = templateTagBindingMapper.selectList(
                new LambdaQueryWrapper<SmsTemplateTagBinding>()
                        .eq(SmsTemplateTagBinding::getAgentConfigId, strategy.getAgentConfigId())
                        .eq(SmsTemplateTagBinding::getIsDelete, 0));
        for (SmsTemplateTagBinding binding : bindings) {
            if (binding.getEngineTemplateId() != null) {
                engineTemplateIdList.add(binding.getEngineTemplateId());
            }
        }
        Set<String> variableSet = new LinkedHashSet<>();
        for (Long engineTemplateId : engineTemplateIdList) {
            SmsTemplate template = templateMapper.selectByApiCodeAndEngineTemplateId(apiCode, engineTemplateId);
            if (template == null || !StringUtils.hasText(template.getBody())) {
                continue;
            }
            Matcher matcher = BODY_VARIABLE_PATTERN.matcher(template.getBody());
            while (matcher.find()) {
                variableSet.add(matcher.group(1).trim());
            }
        }
        variableSet.remove("caseNo");
        variableSet.remove("phone");
        List<String> headers = new ArrayList<>();
        headers.add("caseNo");
        headers.add("phone");
        headers.addAll(variableSet.stream().sorted().collect(Collectors.toList()));
        return headers;
    }

    private void normalizeTaskStartTime(SmsTaskCreateDTO taskDTO) {
        if (TaskTypeEnum.SCHEDULED.getCode().equals(taskDTO.getTaskType())) {
            if (taskDTO.getStartTime() == null) {
                throw new BusinessException("任务开始时间不能为空");
            }
            return;
        }
        if (TaskTypeEnum.REALTIME.getCode().equals(taskDTO.getTaskType())) {
            taskDTO.setStartTime(LocalDateTime.now());
        }
    }
}

package com.br.sms.agenttask.service.impl;

import com.br.sms.agentcommon.aop.RetryableException;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.entity.SmsApiCodeConfig;
import com.br.sms.agentcommon.entity.SmsLlmModel;
import com.br.sms.agentcommon.entity.SmsTemplate;
import com.br.sms.agentcommon.llm.LlmAppGenerateClient;
import com.br.sms.agentcommon.llm.LlmMerchantsRequest;
import com.br.sms.agentcommon.llm.LlmMerchantsResponse;
import com.br.sms.agentcommon.mapper.SmsApiCodeConfigMapper;
import com.br.sms.agentcommon.mapper.SmsLlmModelMapper;
import com.br.sms.agentcommon.mapper.SmsTemplateMapper;
import com.br.sms.agenttask.provider.SmsEngineService;
import com.br.sms.agenttask.provider.dto.EngineTemplateItem;
import com.br.sms.agenttask.service.TemplateSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * 获取模板作业：查有效商户 → 按商户调引擎 2.1 → 按 apicode 物理删除 → 批量插入模板；
 * 再调用一次 LLM llmMerchants 获取模型列表，全量删除 sms_llm_model 后写入一份列表（与商户 api_code 无关）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TemplateSyncServiceImpl implements TemplateSyncService {

    private static final String LLM_SUCCESS_CODE = "000000";
    private static final int BATCH_SIZE = 100;

    private final SmsApiCodeConfigMapper apiCodeConfigMapper;
    private final SmsTemplateMapper templateMapper;
    private final SmsLlmModelMapper llmModelMapper;
    private final SmsEngineService smsEngineService;
    private final LlmAppGenerateClient llmAppGenerateClient;
    private final AlarmApiClient alarmClient;

    @Lazy
    @Autowired
    private TemplateSyncService self;

    @Override
    public void syncAll() {
        List<SmsApiCodeConfig> merchants = apiCodeConfigMapper.selectList(null);
        if (merchants == null || merchants.isEmpty()) {
            log.warn("未查询到有效商户，跳过模板同步");
            return;
        }
        for (SmsApiCodeConfig merchant : merchants) {
            String apiCode = merchant.getApiCode();
            if (apiCode == null || apiCode.isBlank()) {
                continue;
            }
            try {
                self.syncByApiCode(apiCode);
            } catch (Exception e) {
                if (!(e instanceof RetryableException)) {
                    String errorMsg = String.format("获取模板同步失败，apiCode: %s", apiCode);
                    alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "模板/模型同步异常", AlarmSendCodeEnum.TEMPLATE_SYNC_ERROR.getCode());
                }
            }
        }
        try {
            self.syncLlmModelsOnce();
        } catch (Exception e) {
            if (!(e instanceof RetryableException)) {
                String errorMsg = "获取模型同步失败";
                alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "模板/模型同步异常", AlarmSendCodeEnum.TEMPLATE_SYNC_ERROR.getCode());
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void syncByApiCode(String apiCode) {
        List<EngineTemplateItem> items = smsEngineService.fetchTemplateList(apiCode);

        templateMapper.physicalDeleteByApiCode(apiCode);

        if (items == null || items.isEmpty()) {
            return;
        }

        List<SmsTemplate> toInsert = new ArrayList<>();
        for (EngineTemplateItem item : items) {
            SmsTemplate t = new SmsTemplate();
            t.setApiCode(apiCode);
            t.setEngineTemplateId(item.getId() != null ? item.getId().longValue() : null);
            t.setKeyName(item.getKeyName());
            t.setBody(item.getBody());
            toInsert.add(t);
            if (toInsert.size() >= BATCH_SIZE) {
                templateMapper.insertBatch(new ArrayList<>(toInsert));
                toInsert.clear();
            }
        }
        if (!toInsert.isEmpty()) {
            templateMapper.insertBatch(toInsert);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void syncLlmModelsOnce() {
        LlmMerchantsRequest request = new LlmMerchantsRequest();
        LlmMerchantsResponse resp = llmAppGenerateClient.listMerchants(request);
        if (resp == null || resp.getCode() == null || !LLM_SUCCESS_CODE.equals(resp.getCode())
                || resp.getData() == null || resp.getData().isEmpty()) {
            return;
        }
        List<LlmMerchantsResponse.LlmMerchantItem> modelItems = resp.getData();
        llmModelMapper.physicalDeleteAll();
        List<SmsLlmModel> toInsert = new ArrayList<>();
        for (LlmMerchantsResponse.LlmMerchantItem item : modelItems) {
            SmsLlmModel m = new SmsLlmModel();
            m.setLlmMerchantId(item.getLlmMerchantId() != null ? String.valueOf(item.getLlmMerchantId()) : null);
            m.setLlmMerchantName(item.getLlmMerchantName());
            toInsert.add(m);
        }
        for (int i = 0; i < toInsert.size(); i += BATCH_SIZE) {
            int end = Math.min(i + BATCH_SIZE, toInsert.size());
            llmModelMapper.insertBatch(toInsert.subList(i, end));
        }
    }
}

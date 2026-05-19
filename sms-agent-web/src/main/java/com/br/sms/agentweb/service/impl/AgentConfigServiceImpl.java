package com.br.sms.agentweb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.br.sms.agentcommon.entity.SmsAgentConfig;
import com.br.sms.agentcommon.entity.SmsAgentConfigSnapshot;
import com.br.sms.agentcommon.entity.SmsAgentDefaultConfig;
import com.br.sms.agentcommon.entity.SmsAgentPromptRoute;
import com.br.sms.agentcommon.entity.SmsLlmLog;
import com.br.sms.agentcommon.entity.SmsLlmModel;
import com.br.sms.agentcommon.entity.SmsStrategy;
import com.br.sms.agentcommon.entity.SmsTemplate;
import com.br.sms.agentcommon.entity.SmsTemplateTagBinding;
import com.br.sms.agentcommon.util.TemplateVariableFiller;
import com.br.sms.agentcommon.util.ValidationFillResult;
import com.br.sms.agentcommon.dto.ChatMessageForLlm;
import com.br.sms.agentcommon.llm.DecisionLlmCaller;
import com.br.sms.agentcommon.llm.LlmAppGenerateClient;
import com.br.sms.agentcommon.llm.LlmGenerateRequest;
import com.br.sms.agentcommon.llm.LlmGenerateResponse;
import com.br.sms.agentcommon.llm.dto.DecisionLlmCallResult;
import com.br.sms.agentcommon.llm.dto.DecisionTemplateItem;
import com.br.sms.agentcommon.llm.dto.LlmDecisionRequest;
import com.br.sms.agentcommon.llm.dto.LlmDecisionRequestBuilder;
import com.br.sms.agentcommon.llm.dto.LlmDecisionResponse;
import com.br.sms.agentcommon.mapper.SmsLlmLogMapper;
import com.br.sms.agentcommon.mapper.SmsAgentConfigMapper;
import com.br.sms.agentcommon.mapper.SmsAgentConfigSnapshotMapper;
import com.br.sms.agentcommon.mapper.SmsAgentDefaultConfigMapper;
import com.br.sms.agentcommon.mapper.SmsAgentPromptRouteMapper;
import com.br.sms.agentcommon.mapper.SmsLlmModelMapper;
import com.br.sms.agentcommon.mapper.SmsStrategyMapper;
import com.br.sms.agentcommon.mapper.SmsTemplateMapper;
import com.br.sms.agentcommon.mapper.SmsTemplateTagBindingMapper;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.common.enums.EffectiveStatusEnum;
import com.br.sms.agentcommon.common.enums.LlmInvokeStatusEnum;
import com.br.sms.agentcommon.common.enums.LlmRouteModeEnum;
import com.br.sms.agentweb.dto.AgentConfigDTO;
import com.br.sms.agentweb.dto.AgentConfigLoadVO;
import com.br.sms.agentweb.dto.AgentConfigSnapshotContent;
import com.br.sms.agentweb.dto.AgentConfigSnapshotVO;
import com.br.sms.agentweb.dto.AiTagRequestDTO;
import com.br.sms.agentweb.dto.AiTagResultVO;
import com.br.sms.agentweb.dto.LlmModelOptionVO;
import com.br.sms.agentweb.dto.RuleGenerateDTO;
import com.br.sms.agentweb.dto.SandboxTestDTO;
import com.br.sms.agentweb.dto.TemplateWithBindingVO;
import com.br.sms.agentweb.service.AgentConfigService;
import com.br.sms.agentweb.util.AuditUserNames;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Agent编排服务实现类
 *
 * @author Generated
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentConfigServiceImpl implements AgentConfigService {

    private final SmsAgentConfigMapper agentConfigMapper;
    private final SmsAgentPromptRouteMapper promptRouteMapper;
    private final SmsTemplateTagBindingMapper templateTagBindingMapper;
    private final SmsStrategyMapper strategyMapper;
    private final SmsTemplateMapper templateMapper;
    private final SmsAgentConfigSnapshotMapper agentConfigSnapshotMapper;
    private final SmsAgentDefaultConfigMapper defaultConfigMapper;
    private final ObjectMapper objectMapper;
    private final DecisionLlmCaller decisionLlmCaller;
    private final LlmAppGenerateClient llmAppGenerateClient;
    private final SmsLlmModelMapper llmModelMapper;
    private final SmsLlmLogMapper llmLogMapper;
    private final AlarmApiClient alarmClient;

    private static final String PROMPT_TYPE_RULE_GEN = "RULE_GEN";
    private static final String PROMPT_TYPE_TAGGING = "TAGGING";
    /** 调试沙箱业务规则，写 sms_llm_log 时使用 */
    private static final String PROMPT_TYPE_SANDBOX_DECISION = "SANDBOX_DECISION";
    @Override
    public AgentConfigLoadVO loadByStrategyId(Long strategyId) {
        SmsStrategy strategy = strategyMapper.selectById(strategyId);
        if (strategy == null) {
            log.warn("加载编排配置时策略不存在，strategyId={}", strategyId);
            return null;
        }
        String apiCode = strategy.getApiCode();
        Long agentConfigId = strategy.getAgentConfigId();
        if (agentConfigId == null) {
            // 新建策略（无编排 id）：四类默认提示词从 sms_agent_default_config 查并组装返回
            AgentConfigLoadVO vo = new AgentConfigLoadVO();
            vo.setTemplates(listTemplatesWithBinding(apiCode, null));
            vo.setPromptRoutes(defaultPromptRoutesForBlankStrategy());
            vo.setAvailableLlmModels(listAvailableLlmModels());
            fillDefaultPromptsFromDefaultConfig(vo);
            fillDefaultSlientTimes(vo);
            return vo;
        }
        SmsAgentConfig config = agentConfigMapper.selectById(agentConfigId);
        if (config == null) {
            log.warn("策略关联的编排配置不存在，strategyId={}, agentConfigId={}", strategyId, agentConfigId);
            AgentConfigLoadVO vo = new AgentConfigLoadVO();
            vo.setTemplates(listTemplatesWithBinding(apiCode, null));
            vo.setPromptRoutes(defaultPromptRoutesForBlankStrategy());
            vo.setAvailableLlmModels(listAvailableLlmModels());
            fillDefaultPromptsFromDefaultConfig(vo);
            fillDefaultSlientTimes(vo);
            return vo;
        }
        // 修改现有编排：仅从 sms_agent_config 取提示词（buildLoadVO 内已 copy 编排表）
        return buildLoadVO(config, apiCode, agentConfigId);
    }

    private AgentConfigLoadVO buildLoadVO(SmsAgentConfig config, String apiCode, Long agentConfigId) {
        AgentConfigLoadVO vo = new AgentConfigLoadVO();
        BeanUtils.copyProperties(config, vo);
        vo.setInitialEngineTemplateId(config.getInitialTemplateId());
        vo.setTemplates(listTemplatesWithBinding(apiCode, agentConfigId));
        vo.setPromptRoutes(listPromptRoutes(agentConfigId));
        vo.setAvailableLlmModels(listAvailableLlmModels());
        return vo;
    }

    private List<AgentConfigDTO.PromptRouteItem> listPromptRoutes(Long agentConfigId) {
        if (agentConfigId == null) {
            return Collections.emptyList();
        }
        List<SmsAgentPromptRoute> routes = promptRouteMapper.selectList(
                new LambdaQueryWrapper<SmsAgentPromptRoute>()
                        .eq(SmsAgentPromptRoute::getAgentConfigId, agentConfigId)
                        .eq(SmsAgentPromptRoute::getIsDelete, 0));
        return routes.stream().map(r -> {
            AgentConfigDTO.PromptRouteItem item = new AgentConfigDTO.PromptRouteItem();
            item.setPromptType(r.getPromptType());
            item.setRouteMode(r.getRouteMode());
            item.setLlmMerchantId(r.getLlmMerchantId());
            item.setLlmMerchantName(r.getLlmMerchantName());
            item.setCybotToken(r.getCybotToken());
            item.setCybotRobotId(r.getCybotRobotId());
            item.setCybotUserName(r.getCybotUserName());
            return item;
        }).collect(Collectors.toList());
    }

    /**
     * 空白策略首次加载时默认返回四类提示词路由：routeMode=1（AI引擎），llmMerchantId/llmMerchantName 为空由前端在下拉框选择
     */
    private static List<AgentConfigDTO.PromptRouteItem> defaultPromptRoutesForBlankStrategy() {
        List<AgentConfigDTO.PromptRouteItem> list = new ArrayList<>(4);
        for (String promptType : List.of("DECISION", "TAGGING", "RULE_GEN", "SUMMARY")) {
            AgentConfigDTO.PromptRouteItem item = new AgentConfigDTO.PromptRouteItem();
            item.setPromptType(promptType);
            item.setRouteMode(LlmRouteModeEnum.AI_ENGINE.getCode());
            list.add(item);
        }
        return list;
    }

    /**
     * 新建策略（无编排）时从 sms_agent_default_config 查四类默认提示词并填入 vo。
     * key 与字段对应：TAGGING→taggingPrompt，RULE_GEN→ruleGenPrompt，DECISION→businessRulePrompt，SUMMARY→summaryPrompt。
     */
    private void fillDefaultPromptsFromDefaultConfig(AgentConfigLoadVO vo) {
        List<SmsAgentDefaultConfig> list = defaultConfigMapper.selectList(
                new LambdaQueryWrapper<SmsAgentDefaultConfig>()
                        .in(SmsAgentDefaultConfig::getKey, "TAGGING", "RULE_GEN", "DECISION", "SUMMARY")
                        .eq(SmsAgentDefaultConfig::getIsDelete, 0));
        Map<String, String> byKey = list.stream().collect(Collectors.toMap(SmsAgentDefaultConfig::getKey, c -> c.getValue() != null ? c.getValue() : "", (a, b) -> b));
        vo.setTaggingPrompt(byKey.getOrDefault("TAGGING", ""));
        vo.setRuleGenPrompt(byKey.getOrDefault("RULE_GEN", ""));
        vo.setBusinessRulePrompt(byKey.getOrDefault("DECISION", ""));
        vo.setSummaryPrompt(byKey.getOrDefault("SUMMARY", ""));
    }

    /** 新建策略无编排时，工程参数默认静默区间（当日 20:00～次日 08:00） */
    private static void fillDefaultSlientTimes(AgentConfigLoadVO vo) {
        if (vo == null) {
            return;
        }
        vo.setSlientStartTime("20:00:00");
        vo.setSlientEndTime("08:00:00");
    }

    /**
     * 查询可选 LLM 模型列表（sms_llm_model，全表不分商户），供前端「模型」下拉框；返回路由 id + 展示名
     */
    private List<LlmModelOptionVO> listAvailableLlmModels() {
        LambdaQueryWrapper<SmsLlmModel> wrapper = new LambdaQueryWrapper<SmsLlmModel>()
                .orderByAsc(SmsLlmModel::getId);
        List<SmsLlmModel> models = llmModelMapper.selectList(wrapper);
        return models.stream().map(m -> {
            LlmModelOptionVO vo = new LlmModelOptionVO();
            vo.setLlmMerchantId(m.getLlmMerchantId());
            vo.setLlmMerchantName(m.getLlmMerchantName());
            return vo;
        }).collect(Collectors.toList());
    }

    private List<TemplateWithBindingVO> listTemplatesWithBinding(String apiCode, Long agentConfigId) {
        LambdaQueryWrapper<SmsTemplate> wrapper = new LambdaQueryWrapper<SmsTemplate>().eq(SmsTemplate::getApiCode, apiCode);
        List<SmsTemplate> templates = templateMapper.selectList(wrapper);
        Map<Long, SmsTemplateTagBinding> bindingMap = Map.of();
        if (agentConfigId != null) {
            List<SmsTemplateTagBinding> bindings = templateTagBindingMapper.selectList(
                    new LambdaQueryWrapper<SmsTemplateTagBinding>().eq(SmsTemplateTagBinding::getAgentConfigId, agentConfigId));
            bindingMap = bindings.stream().collect(Collectors.toMap(SmsTemplateTagBinding::getEngineTemplateId, b -> b, (a, b) -> b));
        }
        List<TemplateWithBindingVO> result = new ArrayList<>();
        for (SmsTemplate t : templates) {
            TemplateWithBindingVO item = new TemplateWithBindingVO();
            item.setEngineTemplateId(t.getEngineTemplateId());
            item.setKeyName(t.getKeyName());
            item.setBody(t.getBody());
            SmsTemplateTagBinding binding = bindingMap.get(t.getEngineTemplateId());
            item.setSelected(binding != null);
            item.setTagName(binding != null ? binding.getTagName() : null);
            item.setTagSource(binding != null ? binding.getTagSource() : null);
            result.add(item);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public AgentConfigDTO save(AgentConfigDTO configDTO) {
        if (configDTO.getStrategyId() == null) {
            throw new IllegalArgumentException("strategyId不能为空");
        }
        if (CollectionUtils.isEmpty(configDTO.getBindings())) {
            throw new IllegalArgumentException("bindings不能为null");
        }
        if (configDTO.getInitialEngineTemplateId() == null) {
            throw new IllegalArgumentException("初始激活模板必填");
        }
        if (!StringUtils.hasText(configDTO.getSlientStartTime()) || !StringUtils.hasText(configDTO.getSlientEndTime())) {
            throw new IllegalArgumentException("短信静默开始时间、结束时间均不能为空");
        }
        SmsStrategy strategy = strategyMapper.selectById(configDTO.getStrategyId());
        if (strategy == null) {
            throw new IllegalArgumentException("策略不存在");
        }

        SmsAgentConfig config = new SmsAgentConfig();
        BeanUtils.copyProperties(configDTO, config);
        config.setInitialTemplateId(configDTO.getInitialEngineTemplateId());

        String auditEn = AuditUserNames.getUserName();
        if (config.getId() == null) {
            config.setCreateEn(auditEn);
            config.setUpdateEn(auditEn);
            config.setCreateTime(LocalDateTime.now());
            config.setUpdateTime(LocalDateTime.now());
            agentConfigMapper.insert(config);
        } else {
            SmsAgentConfig existing = agentConfigMapper.selectById(config.getId());
            if (existing == null) {
                throw new IllegalArgumentException("编排配置不存在");
            }
            existing.setInitialTemplateId(configDTO.getInitialEngineTemplateId());
            existing.setTaggingPrompt(configDTO.getTaggingPrompt());
            existing.setRuleGenPrompt(configDTO.getRuleGenPrompt());
            existing.setBusinessRulePrompt(configDTO.getBusinessRulePrompt());
            existing.setSummaryPrompt(configDTO.getSummaryPrompt());
            existing.setMockVariable(configDTO.getMockVariable());
            existing.setSlientStartTime(configDTO.getSlientStartTime());
            existing.setSlientEndTime(configDTO.getSlientEndTime());
            existing.setUpdateEn(auditEn);
            existing.setUpdateTime(LocalDateTime.now());
            agentConfigMapper.updateById(existing);
            config = existing;
        }

        Long configId = config.getId();

        // 保存四类提示词路由：物理删除该 agent_config 下全部后再按 DTO 全量插入（避免 uk_agent_prompt 与逻辑删除冲突）
        promptRouteMapper.physicalDeleteByAgentConfigId(configId);
        if (configDTO.getPromptRoutes() != null && !configDTO.getPromptRoutes().isEmpty()) {
            for (AgentConfigDTO.PromptRouteItem item : configDTO.getPromptRoutes()) {
                SmsAgentPromptRoute route = new SmsAgentPromptRoute();
                route.setAgentConfigId(configId);
                route.setPromptType(item.getPromptType());
                route.setRouteMode(item.getRouteMode());
                route.setCybotToken(item.getCybotToken());
                route.setCybotRobotId(item.getCybotRobotId());
                route.setCybotUserName(item.getCybotUserName());
                if (LlmRouteModeEnum.AI_ENGINE.getCode().equals(item.getRouteMode())) {
                    if (!StringUtils.hasText(item.getLlmMerchantId())) {
                        throw new IllegalArgumentException("route_mode=1（AI引擎）时 llm_merchant_id 必填");
                    }
                    route.setLlmMerchantId(item.getLlmMerchantId());
                    route.setLlmMerchantName(item.getLlmMerchantName());
                }
                route.setCreateTime(LocalDateTime.now());
                route.setUpdateTime(LocalDateTime.now());
                promptRouteMapper.insert(route);
            }
        }

        // 物理删除旧绑定，再全量插入新绑定
        templateTagBindingMapper.physicalDeleteByAgentConfigId(configId);

        if (configDTO.getBindings() != null && !configDTO.getBindings().isEmpty()) {
            for (AgentConfigDTO.BindingItem item : configDTO.getBindings()) {
                if (item.getEngineTemplateId() == null) {
                    log.warn("保存编排时绑定项 engineTemplateId 为空，跳过，apiCode={}", strategy.getApiCode());
                    if (alarmClient != null) {
                        alarmClient.sendAlarm("保存编排时绑定项 engineTemplateId 为空，已跳过，apiCode=" + strategy.getApiCode() + ", strategyId=" + configDTO.getStrategyId(),
                                "页面/接口操作异常", AlarmSendCodeEnum.WEB_OPERATION_ERROR.getCode());
                    }
                    continue;
                }
                SmsTemplateTagBinding binding = new SmsTemplateTagBinding();
                binding.setAgentConfigId(configId);
                binding.setEngineTemplateId(item.getEngineTemplateId());
                binding.setTagName(item.getTagName());
                binding.setTagSource(item.getTagSource());
                binding.setCreateTime(LocalDateTime.now());
                binding.setUpdateTime(LocalDateTime.now());
                templateTagBindingMapper.insert(binding);
            }
        }

        LambdaUpdateWrapper<SmsStrategy> updateWrapper = new LambdaUpdateWrapper<SmsStrategy>()
                .eq(SmsStrategy::getId, configDTO.getStrategyId())
                .set(SmsStrategy::getAgentConfigId, configId)
                .set(SmsStrategy::getIsEffective, EffectiveStatusEnum.ACTIVE.getCode())
                .set(SmsStrategy::getIsDelete, 0)
                .set(SmsStrategy::getUpdateEn, auditEn)
                .set(SmsStrategy::getUpdateTime, LocalDateTime.now());
        strategyMapper.update(null, updateWrapper);

        // 保存版本快照：先更新编排与绑定后，将当前内容写入快照表，新快照 is_effective=1，旧快照置 0
        saveSnapshot(config, configDTO.getBindings(), configId, strategy.getApiCode(), configDTO.getSnapshotRemark());

        AgentConfigDTO result = new AgentConfigDTO();
        BeanUtils.copyProperties(config, result);
        result.setStrategyId(configDTO.getStrategyId());
        result.setInitialEngineTemplateId(configDTO.getInitialEngineTemplateId());
        result.setBindings(configDTO.getBindings());
        result.setPromptRoutes(listPromptRoutes(configId));
        return result;
    }

    /** 快照表 remark 字段最大长度 */
    private static final int SNAPSHOT_REMARK_MAX_LENGTH = 100;

    /**
     * 将当前编排配置、路由与绑定写入快照表，新快照 is_effective=1，同 agent_config_id 下其余置 0。
     * 快照 JSON 含 agentConfig、promptRoutes、templateTagBindings（仅已选绑定），恢复时与加载页一致：按 apiCode 加载全部模板再与快照勾选合并。
     */
    private void saveSnapshot(SmsAgentConfig config, List<AgentConfigDTO.BindingItem> bindings, Long configId, String apiCode, String remark) {
        if (configId == null) {
            return;
        }
        AgentConfigSnapshotContent content = new AgentConfigSnapshotContent();
        AgentConfigSnapshotContent.AgentConfigSnapshotAgentPart agentPart = new AgentConfigSnapshotContent.AgentConfigSnapshotAgentPart();
        agentPart.setId(config.getId());
        agentPart.setInitialEngineTemplateId(config.getInitialTemplateId());
        agentPart.setTaggingPrompt(config.getTaggingPrompt());
        agentPart.setRuleGenPrompt(config.getRuleGenPrompt());
        agentPart.setBusinessRulePrompt(config.getBusinessRulePrompt());
        agentPart.setSummaryPrompt(config.getSummaryPrompt());
        agentPart.setMockVariable(config.getMockVariable());
        agentPart.setSlientStartTime(config.getSlientStartTime());
        agentPart.setSlientEndTime(config.getSlientEndTime());
        agentPart.setExtend(null);
        content.setAgentConfig(agentPart);

        content.setPromptRoutes(listPromptRoutes(configId).stream().map(r -> {
            AgentConfigSnapshotContent.PromptRouteItem item = new AgentConfigSnapshotContent.PromptRouteItem();
            item.setPromptType(r.getPromptType());
            item.setRouteMode(r.getRouteMode());
            item.setLlmMerchantId(r.getLlmMerchantId());
            item.setLlmMerchantName(r.getLlmMerchantName());
            item.setCybotToken(r.getCybotToken());
            item.setCybotRobotId(r.getCybotRobotId());
            item.setCybotUserName(r.getCybotUserName());
            return item;
        }).collect(Collectors.toList()));

        List<AgentConfigSnapshotContent.TemplateTagBindingItem> bindingItems = bindings == null
                ? Collections.emptyList()
                : bindings.stream().map(b -> {
                    AgentConfigSnapshotContent.TemplateTagBindingItem item = new AgentConfigSnapshotContent.TemplateTagBindingItem();
                    item.setEngineTemplateId(b.getEngineTemplateId());
                    item.setTagName(b.getTagName());
                    item.setTagSource(b.getTagSource());
                    return item;
                }).collect(Collectors.toList());
        content.setTemplateTagBindings(bindingItems);

        String snapshotJson;
        try {
            snapshotJson = objectMapper.writeValueAsString(content);
        } catch (JsonProcessingException e) {
            String errorMsg = String.format("编排快照 JSON 序列化失败，agentConfigId: %s", configId);
            alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "页面/接口操作异常", AlarmSendCodeEnum.WEB_OPERATION_ERROR.getCode());
            return;
        }

        int nextVersionNo = nextVersionNo(configId);
        agentConfigSnapshotMapper.clearEffectiveByAgentConfigId(configId);

        String trimmedRemark = remark != null && remark.length() > SNAPSHOT_REMARK_MAX_LENGTH
                ? remark.substring(0, SNAPSHOT_REMARK_MAX_LENGTH) : remark;

        SmsAgentConfigSnapshot snapshot = new SmsAgentConfigSnapshot();
        snapshot.setAgentConfigId(configId);
        snapshot.setVersionNo(nextVersionNo);
        snapshot.setSnapshot(snapshotJson);
        snapshot.setRemark(trimmedRemark);
        snapshot.setIsEffective(EffectiveStatusEnum.ACTIVE.getCode());
        String snapshotAuditEn = AuditUserNames.getUserName();
        snapshot.setCreateEn(snapshotAuditEn);
        snapshot.setUpdateEn(snapshotAuditEn);
        agentConfigSnapshotMapper.insert(snapshot);
    }

    /**
     * 查询该 agent_config_id 下当前最大 version_no，返回下一版本号（无记录则 1）
     */
    private int nextVersionNo(Long agentConfigId) {
        LambdaQueryWrapper<SmsAgentConfigSnapshot> wrapper = new LambdaQueryWrapper<SmsAgentConfigSnapshot>()
                .eq(SmsAgentConfigSnapshot::getAgentConfigId, agentConfigId)
                .orderByDesc(SmsAgentConfigSnapshot::getVersionNo)
                .last("LIMIT 1");
        SmsAgentConfigSnapshot latest = agentConfigSnapshotMapper.selectOne(wrapper);
        if (latest == null || latest.getVersionNo() == null) {
            return 1;
        }
        return latest.getVersionNo() + 1;
    }

    @Override
    public List<AgentConfigSnapshotVO> listSnapshots(Long agentConfigId) {
        if (agentConfigId == null) {
            return Collections.emptyList();
        }
        List<SmsAgentConfigSnapshot> list = agentConfigSnapshotMapper.selectList(
                new LambdaQueryWrapper<SmsAgentConfigSnapshot>()
                        .eq(SmsAgentConfigSnapshot::getAgentConfigId, agentConfigId)
                        .orderByDesc(SmsAgentConfigSnapshot::getVersionNo));
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }
        List<AgentConfigSnapshotVO> result = new ArrayList<>(list.size());
        for (SmsAgentConfigSnapshot s : list) {
            AgentConfigSnapshotVO vo = new AgentConfigSnapshotVO();
            vo.setId(s.getId());
            vo.setAgentConfigId(s.getAgentConfigId());
            vo.setVersionNo(s.getVersionNo());
            vo.setRemark(s.getRemark());
            vo.setIsEffective(s.getIsEffective());
            vo.setCreateTime(s.getCreateTime());
            vo.setCreateEn(s.getCreateEn());
            result.add(vo);
        }
        return result;
    }

    @Override
    public AgentConfigLoadVO getSnapshotForRestore(Long snapshotId) {
        if (snapshotId == null) {
            return null;
        }
        SmsAgentConfigSnapshot snapshot = agentConfigSnapshotMapper.selectById(snapshotId);
        if (snapshot == null || snapshot.getSnapshot() == null || snapshot.getSnapshot().isBlank()) {
            log.warn("快照不存在或内容为空，snapshotId={}", snapshotId);
            return null;
        }
        AgentConfigSnapshotContent content;
        try {
            content = objectMapper.readValue(snapshot.getSnapshot(), AgentConfigSnapshotContent.class);
        } catch (JsonProcessingException e) {
            String errorMsg = String.format("快照 JSON 解析失败，snapshotId: %s", snapshotId);
            alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "页面/接口操作异常", AlarmSendCodeEnum.WEB_OPERATION_ERROR.getCode());
            return null;
        }
        if (content == null || content.getAgentConfig() == null) {
            return null;
        }
        Long agentConfigId = snapshot.getAgentConfigId();
        SmsStrategy strategy = strategyMapper.selectOne(
                new LambdaQueryWrapper<SmsStrategy>().eq(SmsStrategy::getAgentConfigId, agentConfigId));
        if (strategy == null) {
            log.warn("快照关联的编排无对应策略，无法加载模板，snapshotId={}, agentConfigId={}", snapshotId, agentConfigId);
            return null;
        }
        String apiCode = strategy.getApiCode();

        AgentConfigLoadVO vo = new AgentConfigLoadVO();
        AgentConfigSnapshotContent.AgentConfigSnapshotAgentPart agentPart = content.getAgentConfig();
        vo.setId(agentPart.getId());
        vo.setInitialEngineTemplateId(agentPart.getInitialEngineTemplateId());
        vo.setTaggingPrompt(agentPart.getTaggingPrompt());
        vo.setRuleGenPrompt(agentPart.getRuleGenPrompt());
        vo.setBusinessRulePrompt(agentPart.getBusinessRulePrompt());
        vo.setSummaryPrompt(agentPart.getSummaryPrompt());
        vo.setMockVariable(agentPart.getMockVariable());
        vo.setSlientStartTime(StringUtils.hasText(agentPart.getSlientStartTime()) ? agentPart.getSlientStartTime() : "20:00:00");
        vo.setSlientEndTime(StringUtils.hasText(agentPart.getSlientEndTime()) ? agentPart.getSlientEndTime() : "08:00:00");

        List<AgentConfigDTO.PromptRouteItem> routeItems = content.getPromptRoutes() == null
                ? Collections.emptyList()
                : content.getPromptRoutes().stream().map(r -> {
            AgentConfigDTO.PromptRouteItem item = new AgentConfigDTO.PromptRouteItem();
            item.setPromptType(r.getPromptType());
            item.setRouteMode(r.getRouteMode());
            item.setLlmMerchantId(r.getLlmMerchantId());
            item.setLlmMerchantName(r.getLlmMerchantName());
            item.setCybotToken(r.getCybotToken());
            item.setCybotRobotId(r.getCybotRobotId());
            item.setCybotUserName(r.getCybotUserName());
            return item;
        }).collect(Collectors.toList());
        vo.setPromptRoutes(routeItems);

        vo.setAvailableLlmModels(listAvailableLlmModels());

        List<TemplateWithBindingVO> allTemplates = listTemplatesWithBinding(apiCode, null);
        Map<Long, AgentConfigSnapshotContent.TemplateTagBindingItem> bindingMap = new HashMap<>();
        if (content.getTemplateTagBindings() != null) {
            for (AgentConfigSnapshotContent.TemplateTagBindingItem b : content.getTemplateTagBindings()) {
                if (b.getEngineTemplateId() != null) {
                    bindingMap.put(b.getEngineTemplateId(), b);
                }
            }
        }
        for (TemplateWithBindingVO t : allTemplates) {
            AgentConfigSnapshotContent.TemplateTagBindingItem binding = bindingMap.get(t.getEngineTemplateId());
            t.setSelected(binding != null);
            t.setTagName(binding != null ? binding.getTagName() : null);
            t.setTagSource(binding != null ? binding.getTagSource() : null);
        }
        vo.setTemplates(allTemplates);
        return vo;
    }

    @Override
    public String generateBusinessRule(RuleGenerateDTO generateDTO) {
        List<RuleGenerateDTO.TemplateTagItem> bindings = generateDTO.getBindings();
        RuleGenerateDTO.RouteFields route = generateDTO.getRoute();
        validateRouteForAiEngine(route, "生成业务规则");
        String llmMerchantId = route.getLlmMerchantId();
        String userContent = buildRuleGenUserContent(bindings);
        LlmGenerateRequest req = new LlmGenerateRequest();
        req.setLlmMerchantId(llmMerchantId);
        req.setMessages(List.of(
                llmMessage("system", generateDTO.getRuleGenPrompt()),
                llmMessage("user", userContent)
        ));
        try {
            LlmGenerateResponse resp = llmAppGenerateClient.generate(req);
            writeRuleGenLlmLog(generateDTO, req, resp, true, null);
            if (resp != null && resp.getData() != null && resp.getData().getFinalContent() != null) {
                return resp.getData().getFinalContent();
            }
        } catch (Exception e) {
            String errorMsg = String.format("生成业务规则 LLM 调用异常，llmMerchantId: %s", llmMerchantId);
            alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "页面/接口操作异常", AlarmSendCodeEnum.WEB_OPERATION_ERROR.getCode());
            writeRuleGenLlmLog(generateDTO, req, null, false, e.getMessage());
        }
        return "LLM 调用失败，请检查路由配置后重试。";
    }

    /**
     * route_mode=1（AI引擎）时 llm_merchant_id 必填；未传或为空则抛异常。
     */
    private static void validateRouteForAiEngine(RuleGenerateDTO.RouteFields route, String apiName) {
        if (route == null) {
            throw new IllegalArgumentException(apiName + "接口：route 必填；route_mode=1 时 llm_merchant_id 必填");
        }
        Integer mode = route.getRouteMode();
        if (LlmRouteModeEnum.requiresLlmMerchantId(mode)) {
            if (!StringUtils.hasText(route.getLlmMerchantId())) {
                throw new IllegalArgumentException(apiName + "接口：route_mode=1（AI引擎）时 llm_merchant_id 必填");
            }
        }
    }

    private static void validateRouteForAiEngine(AiTagRequestDTO request, String apiName) {
        RuleGenerateDTO.RouteFields route = request.getRoute();
        if (route == null) {
            throw new IllegalArgumentException(apiName + "接口：route 必填；route_mode=1 时 llm_merchant_id 必填");
        }
        Integer mode = route.getRouteMode();
        if (LlmRouteModeEnum.requiresLlmMerchantId(mode)) {
            if (!StringUtils.hasText(route.getLlmMerchantId())) {
                throw new IllegalArgumentException(apiName + "接口：route_mode=1（AI引擎）时 llm_merchant_id 必填");
            }
        }
    }

    private static void validateSandboxRoute(SandboxTestDTO testDTO) {
        Integer mode = testDTO.getRouteMode();
        if (LlmRouteModeEnum.requiresLlmMerchantId(mode)) {
            if (!StringUtils.hasText(testDTO.getLlmMerchantId())) {
                throw new IllegalArgumentException("调试沙箱接口：route_mode=1（AI引擎）时 llm_merchant_id 必填");
            }
        }
    }

    private String buildRuleGenUserContent(List<RuleGenerateDTO.TemplateTagItem> bindings) {
        if (bindings == null || bindings.isEmpty()) {
            return "[]";
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (RuleGenerateDTO.TemplateTagItem item : bindings) {
            Map<String, Object> m = new HashMap<>();
            m.put("tag", item.getTagName() != null ? item.getTagName() : "");
            m.put("content", item.getTemplateContent() != null ? item.getTemplateContent() : "");
            list.add(m);
        }
        try {
            return objectMapper.writeValueAsString(list);
        } catch (JsonProcessingException e) {
            String errorMsg = "规则生成 userContent JSON 序列化失败";
            alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "页面/接口操作异常", AlarmSendCodeEnum.WEB_OPERATION_ERROR.getCode());
            return "[]";
        }
    }

    private static LlmGenerateRequest.LlmMessage llmMessage(String role, String content) {
        LlmGenerateRequest.LlmMessage m = new LlmGenerateRequest.LlmMessage();
        m.setRole(role);
        m.setContent(content != null ? content : "");
        return m;
    }

    @Override
    public LlmDecisionResponse debugSandbox(SandboxTestDTO testDTO) {
        if (testDTO.getStrategyId() == null) {
            throw new IllegalArgumentException("策略ID不能为空");
        }
        SmsStrategy strategy = strategyMapper.selectById(testDTO.getStrategyId());
        if (strategy == null) {
            throw new IllegalArgumentException("策略不存在");
        }
        validateSandboxRoute(testDTO);
        String llmMerchantId = testDTO.getLlmMerchantId();
        String effectiveMockVariable = testDTO.getMockVariable() != null ? testDTO.getMockVariable() : "{}";
        if (!StringUtils.hasText(testDTO.getBusinessRulePrompt())) {
            throw new IllegalArgumentException("业务规则提示词必填");
        }
        List<SandboxTestDTO.SandboxTemplateItem> templateList = testDTO.getTemplateList() != null
                ? testDTO.getTemplateList()
                : Collections.emptyList();
        if (templateList.isEmpty()) {
            log.warn("调试沙箱候选模板列表（templateList）为空，拒绝调用 LLM，strategyId={}", testDTO.getStrategyId());
            throw new IllegalArgumentException("候选模板列表不能为空，请至少添加一个模板");
        }

        Map<String, Object> userProfile = new HashMap<>();
        if (StringUtils.hasText(effectiveMockVariable)) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> parsed = objectMapper.readValue(effectiveMockVariable, Map.class);
                if (parsed != null) {
                    userProfile.putAll(parsed);
                }
            } catch (Exception e) {
                log.warn("沙箱 mockVariable JSON 解析失败，mockVariable={}, e={}", effectiveMockVariable, e.getMessage());
            }
        }
        List<ChatMessageForLlm> chatHistory = new ArrayList<>();
        if (testDTO.getChatHistory() != null) {
            for (SandboxTestDTO.ChatHistoryItem item : testDTO.getChatHistory()) {
                ChatMessageForLlm m = new ChatMessageForLlm(
                        item.getRole() != null ? item.getRole() : "c",
                        item.getContent() != null ? item.getContent() : "",
                        item.getTimestamp());
                chatHistory.add(m);
            }
        }
        List<DecisionTemplateItem> availableTemplates = new ArrayList<>();
        for (SandboxTestDTO.SandboxTemplateItem t : templateList) {
            DecisionTemplateItem item = new DecisionTemplateItem();
            item.setId(t.getEngineTemplateId());
            item.setLabel(t.getKeyName());
            item.setContent(t.getBody());
            item.setVariables(t.getBody() != null ? new ArrayList<>(TemplateVariableFiller.extractVariableNames(t.getBody())) : Collections.emptyList());
            availableTemplates.add(item);
        }
        LlmDecisionRequest request = LlmDecisionRequestBuilder.build(
                testDTO.getBusinessRulePrompt(), userProfile, chatHistory, availableTemplates,
                testDTO.getUserInput() != null ? testDTO.getUserInput() : "", llmMerchantId, strategy.getAgentConfigId(),
                testDTO.getCallSummary());

        try {
            DecisionLlmCallResult callResult = decisionLlmCaller.call(request);
            writeSandboxLlmLog(testDTO, request, callResult);
            LlmDecisionResponse response = callResult != null ? callResult.getDecision() : null;
            if (response == null) {
                return unconfiguredSandboxResponse(callResult != null && callResult.getResponseMessage() != null
                        ? callResult.getResponseMessage() : "LLM 未返回结果");
            }
            Map<String, Object> mergedVars = TemplateVariableFiller.mergeVariablesForFill(effectiveMockVariable, response.getVariables());
            Map<Long, String> candidateIdToBody = new HashMap<>();
            for (SandboxTestDTO.SandboxTemplateItem t : templateList) {
                if (t.getEngineTemplateId() != null && t.getBody() != null) {
                    candidateIdToBody.put(t.getEngineTemplateId(), t.getBody());
                }
            }
            ValidationFillResult fillResult = TemplateVariableFiller.validateDecisionAndFill(
                    response.getSelectedTemplateId(), candidateIdToBody, mergedVars);
            if (!fillResult.isSuccess()) {
                log.warn("沙箱校验不通过：{}，strategyId: {}", fillResult.getFailReason(), testDTO.getStrategyId());
                response.setContent(fillResult.getFailReason());
                return response;
            }
            response.setContent(fillResult.getFilledContent());
            return response;
        } catch (Exception e) {
            log.warn("调试沙箱 LLM 调用异常，strategyId={}, e.getMessage()={}", testDTO.getStrategyId(), e.getMessage(), e);
            writeSandboxLlmLog(testDTO, request, null);
            return unconfiguredSandboxResponse("LLM 调用异常：" + e.getMessage());
        }
    }

    /**
     * 调试沙箱 LLM 调用写 sms_llm_log，prompt_type=SANDBOX_DECISION。
     * api_code、strategy_id、agent_config_id 均由 strategyId 查策略得到（入口已校验策略存在）。
     */
    private void writeSandboxLlmLog(SandboxTestDTO testDTO, LlmDecisionRequest request, DecisionLlmCallResult callResult) {
        SmsStrategy strategy = strategyMapper.selectById(testDTO.getStrategyId());
        SmsLlmLog logEntity = new SmsLlmLog();
        logEntity.setApiCode(strategy != null ? strategy.getApiCode() : null);
        logEntity.setStrategyId(strategy != null ? strategy.getId() : null);
        logEntity.setAgentConfigId(strategy != null ? strategy.getAgentConfigId() : null);
        logEntity.setPromptType(PROMPT_TYPE_SANDBOX_DECISION);
        logEntity.setRouteMode(LlmRouteModeEnum.AI_ENGINE.getCode());
        logEntity.setLlmMerchantName(StringUtils.hasText(testDTO.getLlmMerchantName()) ? testDTO.getLlmMerchantName() : testDTO.getLlmMerchantId());
        try {
            logEntity.setSystemPrompt(objectMapper.writeValueAsString(DecisionLlmCaller.buildDecisionSystemContentMap(request)));
        } catch (JsonProcessingException e) {
            logEntity.setSystemPrompt("{}");
        }
        logEntity.setUserPrompt(request.getUserContent() != null ? request.getUserContent() : "");
        logEntity.setLlmRequest(callResult != null ? callResult.getRawLlmRequestJson() : null);
        logEntity.setLlmResponse(callResult != null ? callResult.getRawLlmResponseJson() : null);
        if (callResult != null && callResult.getDecision() != null) {
            logEntity.setSelectedTemplateId(callResult.getDecision().getSelectedTemplateId());
            logEntity.setStatus(LlmInvokeStatusEnum.SUCCESS.getCode());
            if (callResult.getResponseCode() != null && !"000000".equals(callResult.getResponseCode())) {
                logEntity.setStatus(LlmInvokeStatusEnum.FAIL.getCode());
                logEntity.setErrorMessage(callResult.getResponseMessage() != null ? callResult.getResponseMessage() : "code=" + callResult.getResponseCode());
            }
        } else {
            logEntity.setSelectedTemplateId(null);
            logEntity.setStatus(LlmInvokeStatusEnum.FAIL.getCode());
            logEntity.setErrorMessage(callResult != null && callResult.getResponseMessage() != null
                    ? callResult.getResponseMessage() : "LLM 未返回结果或调用异常");
        }
        LocalDateTime now = LocalDateTime.now();
        logEntity.setCreateTime(now);
        logEntity.setUpdateTime(now);
        logEntity.setIsDelete(0);
        llmLogMapper.insert(logEntity);
    }

    /** 沙箱大模型或校验失败时返回，thought 与 content 均为失败原因（前端用 content 展示 failReason） */
    private static LlmDecisionResponse unconfiguredSandboxResponse(String failReason) {
        LlmDecisionResponse r = new LlmDecisionResponse();
        String msg = failReason != null ? failReason : "未配置或调用失败";
        r.setThought(msg);
        r.setContent(msg);
        r.setConfidence(0.0);
        return r;
    }

    /**
     * 与 LlmAppGenerateClient 发送体一致：llmMerchantId + messages 为 JSON 字符串，用于写 log 的原始入参。
     */
    private String buildRawGenerateRequestJson(LlmGenerateRequest req) {
        if (req == null) {
            return null;
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("llmMerchantId", req.getLlmMerchantId());
            body.put("messages", req.getMessages() != null ? objectMapper.writeValueAsString(req.getMessages()) : "[]");
            return objectMapper.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            AlarmApiClient.logErrorAndAlarm(log, alarmClient, "buildRawGenerateRequestJson 序列化失败",
                    "页面/接口操作异常", AlarmSendCodeEnum.WEB_OPERATION_ERROR.getCode(), e);
            return null;
        }
    }

    /**
     * TAGGING 场景：将 LLM 调用前后原始入参、返参写入 sms_llm_log。
     */
    private void writeTaggLlmLog(AiTagRequestDTO request, String systemPrompt, String userPrompt,
                                 LlmGenerateRequest genReq, LlmGenerateResponse resp, boolean success, String errorMessage) {
        SmsStrategy strategy = null;
        if (request.getAgentConfigId() != null) {
            strategy = strategyMapper.selectOne(
                    new LambdaQueryWrapper<SmsStrategy>()
                            .eq(SmsStrategy::getAgentConfigId, request.getAgentConfigId())
                            .last("LIMIT 1"));
        }
        RuleGenerateDTO.RouteFields route = request.getRoute();
        SmsLlmLog logEntity = new SmsLlmLog();
        logEntity.setApiCode(strategy != null ? strategy.getApiCode() : null);
        logEntity.setStrategyId(strategy != null ? strategy.getId() : null);
        logEntity.setAgentConfigId(request.getAgentConfigId());
        logEntity.setPromptType(PROMPT_TYPE_TAGGING);
        logEntity.setRouteMode(route != null ? route.getRouteMode() : null);
        logEntity.setLlmMerchantName(route != null ? route.getLlmMerchantName() : null);
        logEntity.setSystemPrompt(systemPrompt);
        logEntity.setUserPrompt(userPrompt != null ? userPrompt : "");
        logEntity.setLlmRequest(buildRawGenerateRequestJson(genReq));
        try {
            logEntity.setLlmResponse(resp != null ? objectMapper.writeValueAsString(resp) : null);
        } catch (JsonProcessingException e) {
            logEntity.setLlmResponse(null);
        }
        logEntity.setStatus(success ? LlmInvokeStatusEnum.SUCCESS.getCode() : LlmInvokeStatusEnum.FAIL.getCode());
        if (!success && errorMessage != null) {
            logEntity.setErrorMessage(errorMessage);
        }
        LocalDateTime now = LocalDateTime.now();
        logEntity.setCreateTime(now);
        logEntity.setUpdateTime(now);
        logEntity.setIsDelete(0);
        llmLogMapper.insert(logEntity);
    }

    /**
     * RULE_GEN 场景：将 LLM 调用前后原始入参、返参写入 sms_llm_log。
     */
    private void writeRuleGenLlmLog(RuleGenerateDTO dto, LlmGenerateRequest req, LlmGenerateResponse resp, boolean success, String errorMessage) {
        SmsStrategy strategy = null;
        if (dto.getAgentConfigId() != null) {
            strategy = strategyMapper.selectOne(
                    new LambdaQueryWrapper<SmsStrategy>()
                            .eq(SmsStrategy::getAgentConfigId, dto.getAgentConfigId())
                            .last("LIMIT 1"));
        }
        RuleGenerateDTO.RouteFields route = dto.getRoute();
        SmsLlmLog logEntity = new SmsLlmLog();
        logEntity.setApiCode(strategy != null ? strategy.getApiCode() : null);
        logEntity.setStrategyId(strategy != null ? strategy.getId() : null);
        logEntity.setAgentConfigId(dto.getAgentConfigId());
        logEntity.setPromptType(PROMPT_TYPE_RULE_GEN);
        logEntity.setRouteMode(route != null ? route.getRouteMode() : null);
        logEntity.setLlmMerchantName(route != null ? route.getLlmMerchantName() : null);
        logEntity.setSystemPrompt(dto.getRuleGenPrompt());
        try {
            logEntity.setUserPrompt(req != null && req.getMessages() != null && !req.getMessages().isEmpty()
                    ? (req.getMessages().get(1).getContent() != null ? req.getMessages().get(1).getContent() : "")
                    : "");
        } catch (Exception e) {
            logEntity.setUserPrompt("");
        }
        logEntity.setLlmRequest(buildRawGenerateRequestJson(req));
        try {
            logEntity.setLlmResponse(resp != null ? objectMapper.writeValueAsString(resp) : null);
        } catch (JsonProcessingException e) {
            logEntity.setLlmResponse(null);
        }
        logEntity.setStatus(success ? LlmInvokeStatusEnum.SUCCESS.getCode() : LlmInvokeStatusEnum.FAIL.getCode());
        if (!success && errorMessage != null) {
            logEntity.setErrorMessage(errorMessage);
        }
        LocalDateTime now = LocalDateTime.now();
        logEntity.setCreateTime(now);
        logEntity.setUpdateTime(now);
        logEntity.setIsDelete(0);
        llmLogMapper.insert(logEntity);
    }

    @Override
    public AiTagResultVO aiTag(AiTagRequestDTO request) {
        if (request == null || request.getTaggingPrompt() == null || request.getBindings() == null) {
            throw new IllegalArgumentException("打标提示词和bindings不能为空");
        }
        validateRouteForAiEngine(request, "AI打标");
        List<RuleGenerateDTO.TemplateTagItem> toTag = request.getBindings().stream()
                .filter(b -> b.getTagName() == null || b.getTagName().isBlank())
                .collect(Collectors.toList());
        if (toTag.isEmpty()) {
            throw new IllegalArgumentException("没有需要打标的模板");
        }
        String userContent = buildAiTagUserContent(toTag);
        String llmMerchantId = request.getRoute().getLlmMerchantId();
        LlmGenerateRequest genReq = new LlmGenerateRequest();
        genReq.setLlmMerchantId(llmMerchantId);
        genReq.setMessages(List.of(
                llmMessage("system", request.getTaggingPrompt()),
                llmMessage("user", userContent)
        ));
        try {
            LlmGenerateResponse resp = llmAppGenerateClient.generate(genReq);
            writeTaggLlmLog(request, request.getTaggingPrompt(), userContent, genReq, resp, true, null);
            String finalContent = resp != null && resp.getData() != null ? resp.getData().getFinalContent() : null;
            List<AiTagResultVO.AiTagItem> parsed = parseAiTagResponse(finalContent, toTag);
            AiTagResultVO vo = new AiTagResultVO();
            vo.setSummary("AI 打标成功：共 " + toTag.size() + " 条模板");
            vo.setModel(llmMerchantId);
            vo.setParsed(parsed);
            return vo;
        } catch (Exception e) {
            String errorMsg = String.format("AI 打标 LLM 调用异常，llmMerchantId: %s", llmMerchantId);
            alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "页面/接口操作异常", AlarmSendCodeEnum.WEB_OPERATION_ERROR.getCode());
            writeTaggLlmLog(request, request.getTaggingPrompt(), userContent, genReq, null, false, e.getMessage());
            throw new IllegalArgumentException("AI 打标调用失败：" + e.getMessage());
        }
    }

    private String buildAiTagUserContent(List<RuleGenerateDTO.TemplateTagItem> items) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (RuleGenerateDTO.TemplateTagItem item : items) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", item.getEngineTemplateId() != null ? item.getEngineTemplateId() : 0);
            m.put("content", item.getTemplateContent() != null ? item.getTemplateContent() : "");
            list.add(m);
        }
        try {
            return objectMapper.writeValueAsString(list);
        } catch (JsonProcessingException e) {
            String errorMsg = "AI 打标 userContent JSON 序列化失败";
            alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "页面/接口操作异常", AlarmSendCodeEnum.WEB_OPERATION_ERROR.getCode());
            return "[]";
        }
    }

    @SuppressWarnings("unchecked")
    private List<AiTagResultVO.AiTagItem> parseAiTagResponse(String finalContent, List<RuleGenerateDTO.TemplateTagItem> toTag) {
        List<AiTagResultVO.AiTagItem> result = new ArrayList<>();
        if (finalContent == null || finalContent.isBlank()) {
            return result;
        }
        try {
            Map<String, Object> map = objectMapper.readValue(finalContent, Map.class);
            if (map == null) {
                return result;
            }
            for (RuleGenerateDTO.TemplateTagItem item : toTag) {
                Long eid = item.getEngineTemplateId();
                if (eid == null) {
                    continue;
                }
                Object val = map.get(String.valueOf(eid));
                AiTagResultVO.AiTagItem out = new AiTagResultVO.AiTagItem();
                out.setEngineTemplateId(eid);
                out.setTagName(val != null ? val.toString() : null);
                result.add(out);
            }
        } catch (Exception e) {
            log.warn("AI 打标响应解析失败，使用空结果，content={}, e.getMessage()={}", finalContent, e.getMessage(), e);
        }
        return result;
    }
}

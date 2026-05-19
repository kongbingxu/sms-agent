package com.br.sms.agentweb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.br.sms.agentcommon.common.PageResult;
import com.br.sms.agentcommon.common.enums.EffectiveStatusEnum;
import com.br.sms.agentcommon.entity.SmsApiCodeConfig;
import com.br.sms.agentcommon.entity.SmsAgentConfig;
import com.br.sms.agentcommon.entity.SmsAgentPromptRoute;
import com.br.sms.agentcommon.entity.SmsStrategy;
import com.br.sms.agentcommon.entity.SmsTemplateTagBinding;
import com.br.sms.agentcommon.mapper.SmsAgentConfigMapper;
import com.br.sms.agentcommon.mapper.SmsAgentPromptRouteMapper;
import com.br.sms.agentcommon.mapper.SmsApiCodeConfigMapper;
import com.br.sms.agentcommon.dto.StrategyListQueryParam;
import com.br.sms.agentcommon.mapper.SmsStrategyMapper;
import com.br.sms.agentcommon.mapper.SmsTemplateTagBindingMapper;
import com.br.sms.agentcommon.util.PageUtil;
import com.br.sms.agentweb.dto.StrategyCreateDTO;
import com.br.sms.agentweb.dto.StrategyQueryDTO;
import com.br.sms.agentweb.dto.StrategyVO;
import com.br.sms.agentweb.service.StrategyService;
import com.br.sms.agentweb.util.AuditUserNames;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/**
 * 策略服务实现类
 *
 * @author Generated
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StrategyServiceImpl implements StrategyService {

    private final SmsStrategyMapper strategyMapper;
    private final SmsApiCodeConfigMapper apiCodeConfigMapper;
    private final SmsAgentConfigMapper agentConfigMapper;
    private final SmsAgentPromptRouteMapper promptRouteMapper;
    private final SmsTemplateTagBindingMapper templateTagBindingMapper;

    @Override
    public PageResult<StrategyVO> list(StrategyQueryDTO queryDTO) {
        Page<SmsStrategy> page = PageUtil.createPage(queryDTO.getCurrent(), queryDTO.getSize());
        StrategyListQueryParam query = new StrategyListQueryParam();
        query.setApiCode(queryDTO.getApiCode());
        query.setKeyword(queryDTO.getKeyword());
        IPage<SmsStrategy> result = strategyMapper.selectStrategyPage(page, query);

        List<SmsStrategy> records = result.getRecords();
        Map<String, String> apiCodeToMerchantName = resolveMerchantNames(
                records.stream().map(SmsStrategy::getApiCode).filter(StringUtils::hasText).collect(Collectors.toSet()));

        List<StrategyVO> voList = records.stream()
                .map(s -> convertToVO(s, apiCodeToMerchantName.get(s.getApiCode())))
                .collect(Collectors.toList());

        return new PageResult<>(voList, result.getTotal(), result.getCurrent(), result.getSize());
    }

    @Override
    public StrategyVO getByStrategyCode(String strategyCode) {
        LambdaQueryWrapper<SmsStrategy> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SmsStrategy::getStrategyCode, strategyCode);
        SmsStrategy strategy = strategyMapper.selectOne(wrapper);
        if (strategy == null) {
            return null;
        }
        String merchantName = null;
        if (StringUtils.hasText(strategy.getApiCode())) {
            LambdaQueryWrapper<SmsApiCodeConfig> mw = new LambdaQueryWrapper<>();
            mw.eq(SmsApiCodeConfig::getApiCode, strategy.getApiCode()).last("LIMIT 1");
            SmsApiCodeConfig config = apiCodeConfigMapper.selectOne(mw);
            if (config != null) {
                merchantName = config.getMerchantName();
            }
        }
        return convertToVO(strategy, merchantName);
    }

    @Override
    public List<StrategyVO> listSourceOptions(String apiCode) {
        if (!StringUtils.hasText(apiCode)) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<SmsStrategy> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SmsStrategy::getApiCode, apiCode)
                .eq(SmsStrategy::getIsEffective, EffectiveStatusEnum.ACTIVE.getCode())
                .orderByDesc(SmsStrategy::getCreateTime);
        List<SmsStrategy> list = strategyMapper.selectList(wrapper);
        return list.stream().map(s -> convertToVO(s, null)).collect(Collectors.toList());
    }

    @Override
    public List<StrategyVO> listEffectiveOptions(List<String> apicodes, String apiCode) {
        List<SmsStrategy> list = strategyMapper.selectEffectiveOptions(apicodes, apiCode);
        Set<String> apiCodes = list.stream().map(SmsStrategy::getApiCode).filter(StringUtils::hasText).collect(Collectors.toSet());
        Map<String, String> apiCodeToMerchantName = resolveMerchantNames(apiCodes);
        return list.stream()
                .map(s -> convertToVO(s, apiCodeToMerchantName.get(s.getApiCode())))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public StrategyVO create(StrategyCreateDTO createDTO) {
        if (StringUtils.hasText(createDTO.getStrategyName())) {
            Long exist = strategyMapper.selectCount(
                    new LambdaQueryWrapper<SmsStrategy>()
                            .eq(SmsStrategy::getStrategyName, createDTO.getStrategyName().trim()));
            if (exist != null && exist > 0) {
                throw new IllegalArgumentException("策略名称已存在");
            }
        }
        String strategyCode = createDTO.getStrategyCode();
        if (createDTO.getSourceStrategyId() == null) {
            // 空白策略：agent_config_id=null, is_delete=0, is_effective=0（未配置编排为失效）
            SmsStrategy strategy = new SmsStrategy();
            strategy.setStrategyCode(strategyCode);
            strategy.setApiCode(createDTO.getApiCode());
            strategy.setStrategyName(createDTO.getStrategyName());
            strategy.setUserType(createDTO.getUserType());
            strategy.setAgentConfigId(null);
            strategy.setIsDelete(0);
            strategy.setIsEffective(EffectiveStatusEnum.INACTIVE.getCode());
            strategy.setCreateEn(AuditUserNames.getUserName());
            strategy.setUpdateEn(AuditUserNames.getUserName());
            strategy.setCreateTime(LocalDateTime.now());
            strategy.setUpdateTime(LocalDateTime.now());
            strategyMapper.insert(strategy);
            return convertToVO(strategy, null);
        }

        // 复制已有策略
        Long sourceStrategyId = createDTO.getSourceStrategyId();
        SmsStrategy source = strategyMapper.selectById(sourceStrategyId);
        if (source == null) {
            throw new IllegalArgumentException("源策略不存在或已删除");
        }
        if (!createDTO.getApiCode().equals(source.getApiCode())) {
            throw new IllegalArgumentException("源策略商户与当前选择商户不一致");
        }
        if (source.getAgentConfigId() == null) {
            throw new IllegalArgumentException("源策略未配置Agent编排，无法复制");
        }
        if (source.getIsEffective() == null
                || !EffectiveStatusEnum.ACTIVE.getCode().equals(source.getIsEffective())) {
            throw new IllegalArgumentException("源策略非有效状态，仅可复制有效策略");
        }

        SmsAgentConfig sourceConfig = agentConfigMapper.selectById(source.getAgentConfigId());
        if (sourceConfig == null) {
            throw new IllegalArgumentException("源策略Agent配置不存在");
        }

        // 复制 sms_agent_config
        SmsAgentConfig newConfig = new SmsAgentConfig();
        BeanUtils.copyProperties(sourceConfig, newConfig);
        newConfig.setId(null);
        newConfig.setCreateEn(AuditUserNames.getUserName());
        newConfig.setUpdateEn(AuditUserNames.getUserName());
        newConfig.setCreateTime(LocalDateTime.now());
        newConfig.setUpdateTime(LocalDateTime.now());
        agentConfigMapper.insert(newConfig);
        Long newAgentConfigId = newConfig.getId();

        // 复制 sms_template_tag_binding
        LambdaQueryWrapper<SmsTemplateTagBinding> bindingWrapper = new LambdaQueryWrapper<>();
        bindingWrapper.eq(SmsTemplateTagBinding::getAgentConfigId, source.getAgentConfigId());
        List<SmsTemplateTagBinding> sourceBindings = templateTagBindingMapper.selectList(bindingWrapper);
        for (SmsTemplateTagBinding b : sourceBindings) {
            SmsTemplateTagBinding nb = new SmsTemplateTagBinding();
            BeanUtils.copyProperties(b, nb);
            nb.setId(null);
            nb.setAgentConfigId(newAgentConfigId);
            nb.setCreateTime(LocalDateTime.now());
            nb.setUpdateTime(LocalDateTime.now());
            templateTagBindingMapper.insert(nb);
        }

        // 复制 sms_agent_prompt_route
        LambdaQueryWrapper<SmsAgentPromptRoute> routeWrapper = new LambdaQueryWrapper<>();
        routeWrapper.eq(SmsAgentPromptRoute::getAgentConfigId, source.getAgentConfigId())
                .eq(SmsAgentPromptRoute::getIsDelete, 0);
        List<SmsAgentPromptRoute> sourceRoutes = promptRouteMapper.selectList(routeWrapper);
        for (SmsAgentPromptRoute r : sourceRoutes) {
            SmsAgentPromptRoute nr = new SmsAgentPromptRoute();
            BeanUtils.copyProperties(r, nr);
            nr.setId(null);
            nr.setAgentConfigId(newAgentConfigId);
            nr.setCreateTime(LocalDateTime.now());
            nr.setUpdateTime(LocalDateTime.now());
            promptRouteMapper.insert(nr);
        }

        // 写入新策略：agent_config_id=新ID, is_delete=0, is_effective=1（复制即已配置编排）
        SmsStrategy strategy = new SmsStrategy();
        strategy.setStrategyCode(strategyCode);
        strategy.setApiCode(createDTO.getApiCode());
        strategy.setStrategyName(createDTO.getStrategyName());
        strategy.setUserType(createDTO.getUserType());
        strategy.setAgentConfigId(newAgentConfigId);
        strategy.setIsDelete(0);
        strategy.setIsEffective(EffectiveStatusEnum.ACTIVE.getCode());
        strategy.setCreateEn(AuditUserNames.getUserName());
        strategy.setUpdateEn(AuditUserNames.getUserName());
        strategy.setCreateTime(LocalDateTime.now());
        strategy.setUpdateTime(LocalDateTime.now());
        strategyMapper.insert(strategy);
        return convertToVO(strategy, null);
    }

    @Override
    public String generateStrategyCode() {
        return doGenerateStrategyCode();
    }

    /**
     * 生成策略编号（后端维护），格式：SmsStrategy + yyyyMMddHHmmss + 4位随机数字，如 SmsStrategy202602261435223333
     */
    private String doGenerateStrategyCode() {
        String dateTimePart = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        int randomFour = ThreadLocalRandom.current().nextInt(1000, 10000);
        return "SmsStrategy" + dateTimePart + randomFour;
    }

    private Map<String, String> resolveMerchantNames(Set<String> apiCodes) {
        if (apiCodes == null || apiCodes.isEmpty()) {
            return Collections.emptyMap();
        }
        LambdaQueryWrapper<SmsApiCodeConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(SmsApiCodeConfig::getApiCode, apiCodes);
        List<SmsApiCodeConfig> list = apiCodeConfigMapper.selectList(wrapper);
        return list.stream().collect(Collectors.toMap(SmsApiCodeConfig::getApiCode, SmsApiCodeConfig::getMerchantName, (a, b) -> a));
    }

    /**
     * 转换为VO（带商户名称）
     */
    private StrategyVO convertToVO(SmsStrategy strategy, String merchantName) {
        StrategyVO vo = new StrategyVO();
        BeanUtils.copyProperties(strategy, vo);
        vo.setMerchantName(merchantName);
        return vo;
    }
}

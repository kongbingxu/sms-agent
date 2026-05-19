package com.br.sms.agentweb.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.br.sms.agentcommon.entity.SmsAgentDefaultConfig;
import com.br.sms.agentcommon.mapper.SmsAgentDefaultConfigMapper;
import com.br.sms.agentweb.dto.DefaultConfigBatchUpdateDTO;
import com.br.sms.agentweb.dto.DefaultConfigKeyValueUpdateDTO;
import com.br.sms.agentweb.dto.DefaultConfigVO;
import com.br.sms.agentweb.exception.BusinessException;
import com.br.sms.agentcommon.service.SmsAgentDefaultConfigReader;
import com.br.sms.agentweb.service.DefaultConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 默认配置服务实现（sms_agent_default_config）
 */
@Service
@RequiredArgsConstructor
public class DefaultConfigServiceImpl implements DefaultConfigService {

    private final SmsAgentDefaultConfigMapper defaultConfigMapper;
    private final SmsAgentDefaultConfigReader defaultConfigReader;

    @Override
    public List<DefaultConfigVO> list() {
        List<SmsAgentDefaultConfig> list = defaultConfigMapper.selectList(
                new LambdaQueryWrapper<SmsAgentDefaultConfig>().orderByAsc(SmsAgentDefaultConfig::getKey));
        return list.stream().map(this::toVO).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<DefaultConfigVO> batchUpdateByKey(DefaultConfigBatchUpdateDTO dto) {
        List<DefaultConfigKeyValueUpdateDTO> items = dto.getItems();
        LinkedHashSet<String> orderedKeys = new LinkedHashSet<>();
        for (DefaultConfigKeyValueUpdateDTO item : items) {
            if (!orderedKeys.add(item.getKey())) {
                throw new BusinessException("批量更新中存在重复的 key: " + item.getKey());
            }
        }
        List<String> keys = new ArrayList<>(orderedKeys);
        List<SmsAgentDefaultConfig> existingRows = defaultConfigMapper.selectList(
                new LambdaQueryWrapper<SmsAgentDefaultConfig>().in(SmsAgentDefaultConfig::getKey, keys));
        Set<String> existingKeys = existingRows.stream()
                .map(SmsAgentDefaultConfig::getKey)
                .collect(Collectors.toSet());
        List<String> missing = keys.stream().filter(k -> !existingKeys.contains(k)).collect(Collectors.toList());
        if (!missing.isEmpty()) {
            throw new BusinessException("不存在的配置键: " + String.join(", ", missing));
        }
        LocalDateTime now = LocalDateTime.now();
        for (DefaultConfigKeyValueUpdateDTO item : items) {
            LambdaUpdateWrapper<SmsAgentDefaultConfig> u = new LambdaUpdateWrapper<SmsAgentDefaultConfig>()
                    .eq(SmsAgentDefaultConfig::getKey, item.getKey())
                    .set(SmsAgentDefaultConfig::getValue, item.getValue())
                    .set(SmsAgentDefaultConfig::getUpdateTime, now);
            defaultConfigMapper.update(null, u);
        }
        defaultConfigReader.invalidateDefaultConfigKeys(keys);
        return list();
    }

    private DefaultConfigVO toVO(SmsAgentDefaultConfig e) {
        DefaultConfigVO vo = new DefaultConfigVO();
        BeanUtils.copyProperties(e, vo);
        return vo;
    }
}

package com.br.sms.agentcommon.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.br.sms.agentcommon.entity.SmsMqIdempotent;
import com.br.sms.agentcommon.mapper.SmsMqIdempotentMapper;
import com.br.sms.agentcommon.service.MqIdempotentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * MQ 幂等表服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MqIdempotentServiceImpl implements MqIdempotentService {

    private final SmsMqIdempotentMapper smsMqIdempotentMapper;

    @Override
    public boolean insertIfAbsent(SmsMqIdempotent row) {
        try {
            smsMqIdempotentMapper.insert(row);
            return true;
        } catch (DuplicateKeyException e) {
            return false;
        } catch (DataIntegrityViolationException e) {
            if (e.getMessage() != null && e.getMessage().contains("Duplicate")) {
                return false;
            }
            throw e;
        }
    }

    @Override
    public SmsMqIdempotent findByIdempotentKey(Long idempotentKey) {
        if (idempotentKey == null) {
            return null;
        }
        return smsMqIdempotentMapper.selectOne(
                new LambdaQueryWrapper<SmsMqIdempotent>()
                        .eq(SmsMqIdempotent::getIdempotentKey, idempotentKey)
                        .eq(SmsMqIdempotent::getIsDelete, 0)
                        .last("LIMIT 1"));
    }

    @Override
    public void markFinished(Long id, String apiCode) {
        if (id == null) {
            log.warn("MqIdempotentService.markFinished 跳过：id 为空");
            return;
        }
        LambdaUpdateWrapper<SmsMqIdempotent> w = new LambdaUpdateWrapper<>();
        w.eq(SmsMqIdempotent::getId, id)
                .set(SmsMqIdempotent::getIsFinished, 1)
                .set(SmsMqIdempotent::getApiCode, apiCode);
        smsMqIdempotentMapper.update(null, w);
    }
}

package com.br.sms.agentcommon.service;

import com.br.sms.agentcommon.entity.SmsMqIdempotent;

/**
 * MQ 幂等表读写
 */
public interface MqIdempotentService {

    /**
     * 插入幂等行；唯一键冲突时返回 false
     */
    boolean insertIfAbsent(SmsMqIdempotent row);

    /**
     * 按幂等键查询未删除记录
     */
    SmsMqIdempotent findByIdempotentKey(Long idempotentKey);

    /**
     * 标记完成并刷新 api_code
     */
    void markFinished(Long id, String apiCode);
}

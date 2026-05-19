package com.br.sms.agentcommon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.br.sms.agentcommon.entity.SmsMqIdempotent;
import org.apache.ibatis.annotations.Mapper;

/**
 * MQ 幂等表 Mapper
 */
@Mapper
public interface SmsMqIdempotentMapper extends BaseMapper<SmsMqIdempotent> {
}

package com.br.sms.agentcommon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.br.sms.agentcommon.entity.SmsAgentConfigSnapshot;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/**
 * Agent 编排配置快照表 Mapper
 *
 * @author Generated
 */
@Mapper
public interface SmsAgentConfigSnapshotMapper extends BaseMapper<SmsAgentConfigSnapshot> {

    /**
     * 将指定 agent_config_id 下所有快照的 is_effective 置为 0
     */
    @Update("UPDATE sms_agent_config_snapshot SET is_effective = 0 WHERE agent_config_id = #{agentConfigId}")
    int clearEffectiveByAgentConfigId(@Param("agentConfigId") Long agentConfigId);
}

package com.br.sms.agentcommon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.br.sms.agentcommon.entity.SmsAgentPromptRoute;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 编排提示词路由配置表 Mapper 接口
 *
 * @author Generated
 */
@Mapper
public interface SmsAgentPromptRouteMapper extends BaseMapper<SmsAgentPromptRoute> {

    /**
     * 物理删除指定 agent_config_id 下所有路由（避免 uk_agent_prompt 与逻辑删除冲突）
     */
    @Delete("DELETE FROM sms_agent_prompt_route WHERE agent_config_id = #{agentConfigId}")
    int physicalDeleteByAgentConfigId(@Param("agentConfigId") Long agentConfigId);
}

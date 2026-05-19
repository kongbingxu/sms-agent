package com.br.sms.agentcommon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.br.sms.agentcommon.entity.SmsTemplateTagBinding;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 模板标签绑定表 Mapper接口
 * 
 * @author Generated
 */
@Mapper
public interface SmsTemplateTagBindingMapper extends BaseMapper<SmsTemplateTagBinding> {

    /**
     * 按 agent_config_id 物理删除绑定记录（绕过 @TableLogic 逻辑删除）
     */
    @Delete("DELETE FROM sms_template_tag_binding WHERE agent_config_id = #{agentConfigId}")
    int physicalDeleteByAgentConfigId(@Param("agentConfigId") Long agentConfigId);
}

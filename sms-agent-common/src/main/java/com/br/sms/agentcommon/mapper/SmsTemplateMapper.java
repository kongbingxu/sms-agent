package com.br.sms.agentcommon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.br.sms.agentcommon.entity.SmsTemplate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 模板表 Mapper 接口
 *
 * @author Generated
 */
@Mapper
public interface SmsTemplateMapper extends BaseMapper<SmsTemplate> {

    /**
     * 按商户物理删除模板（供获取模板作业全量覆盖使用，绕过逻辑删除）
     */
    int physicalDeleteByApiCode(@Param("apiCode") String apiCode);

    /**
     * 批量插入模板（供获取模板作业使用）
     */
    void insertBatch(@Param("list") List<SmsTemplate> list);

    /**
     * 按商户 + 短信引擎模板ID 查询一条模板（用于根据 engine_template_id 取 body/keyName 等）
     */
    default SmsTemplate selectByApiCodeAndEngineTemplateId(String apiCode, Long engineTemplateId) {
        if (apiCode == null || engineTemplateId == null) {
            return null;
        }
        return selectOne(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<SmsTemplate>()
                .eq(SmsTemplate::getApiCode, apiCode)
                .eq(SmsTemplate::getEngineTemplateId, engineTemplateId)
                .last("LIMIT 1"));
    }
}

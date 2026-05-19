package com.br.sms.agentcommon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.br.sms.agentcommon.entity.SmsLlmModel;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * LLM 模型表 Mapper 接口
 *
 * @author Generated
 */
@Mapper
public interface SmsLlmModelMapper extends BaseMapper<SmsLlmModel> {

    /**
     * 全表物理删除（供获取模型同步全量覆盖使用）
     */
    int physicalDeleteAll();

    /**
     * 批量插入模型（供获取模型同步使用）
     */
    void insertBatch(@Param("list") List<SmsLlmModel> list);
}

package com.br.sms.agentcommon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.br.sms.agentcommon.entity.SmsMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 消息表 Mapper 接口
 *
 * @author Generated
 */
@Mapper
public interface SmsMessageMapper extends BaseMapper<SmsMessage> {

    /**
     * 按 task_id、round、message_type 统计 request_id 去重后的数量（仅未删除记录）
     */
    Long countDistinctRequestIdByTaskIdAndRoundAndMessageType(
            @Param("taskId") Long taskId,
            @Param("round") Integer round,
            @Param("messageType") Integer messageType);
}

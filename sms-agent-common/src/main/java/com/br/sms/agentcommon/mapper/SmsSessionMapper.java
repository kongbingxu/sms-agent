package com.br.sms.agentcommon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.br.sms.agentcommon.dto.SmsDetailJoinDTO;
import com.br.sms.agentcommon.entity.SmsSession;
import com.br.sms.agentcommon.mysqlInterceptor.AddDataAuth;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 会话表 Mapper接口
 * 
 * @author Generated
 */
@Mapper
public interface SmsSessionMapper extends BaseMapper<SmsSession> {

    /**
     * 交互短信明细分页（跨任务）：case left join session/task/strategy
     */
    @AddDataAuth
    IPage<SmsDetailJoinDTO> selectSmsDetailPage(IPage<SmsDetailJoinDTO> page,
                                                @Param("apiCode") String apiCode,
                                                @Param("taskId") Long taskId,
                                                @Param("taskName") String taskName,
                                                @Param("strategyId") Long strategyId,
                                                @Param("strategyName") String strategyName,
                                                @Param("startTime") LocalDateTime startTime,
                                                @Param("endTime") LocalDateTime endTime,
                                                @Param("caseNo") String caseNo,
                                                @Param("phone") String phone,
                                                @Param("status") Integer status,
                                                @Param("operator") String operator,
                                                @Param("regLocation") String regLocation,
                                                @Param("blacklistType") Integer blacklistType);
}

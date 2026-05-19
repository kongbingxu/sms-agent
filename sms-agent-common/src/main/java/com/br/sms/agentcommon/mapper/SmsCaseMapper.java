package com.br.sms.agentcommon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.br.sms.agentcommon.dto.CaseSessionJoinDTO;
import com.br.sms.agentcommon.dto.SessionInteractionRoundDTO;
import com.br.sms.agentcommon.entity.SmsCase;
import com.br.sms.agentcommon.mysqlInterceptor.AddDataAuth;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 案件表 Mapper 接口 (sms_case)
 *
 * @author Generated
 */
@Mapper
public interface SmsCaseMapper extends BaseMapper<SmsCase> {

    /**
     * 批量插入案件
     */
    void insertBatch(@Param("list") List<SmsCase> list);

    /**
     * 批量插入案件（INSERT IGNORE，依赖 uk_sms_case_task_request：同 task 下重复 request_id 静默跳过）
     *
     * @return 驱动返回的影响行数（具体语义以 JDBC/MySQL 为准，可作观测）
     */
    int insertBatchIgnore(@Param("list") List<SmsCase> list);

    /**
     * 分页查询：案件表 left join 会话表（按案件编号）
     */
    @AddDataAuth
    IPage<CaseSessionJoinDTO> selectCaseWithSessionPage(IPage<CaseSessionJoinDTO> page,
                                                        @Param("taskId") Long taskId,
                                                        @Param("phone") String phone,
                                                        @Param("caseNo") String caseNo,
                                                        @Param("status") Integer status);

    /**
     * 按会话ID批量统计交互轮数（message_type=2，按 request_id 去重）
     */
    List<SessionInteractionRoundDTO> selectInteractionRoundsBySessionIds(@Param("sessionIds") List<Long> sessionIds);
}

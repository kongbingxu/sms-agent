package com.br.sms.agentcommon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.br.sms.agentcommon.dto.SmsTaskListQueryParam;
import com.br.sms.agentcommon.entity.SmsTask;
import com.br.sms.agentcommon.mysqlInterceptor.AddDataAuth;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 短信任务表 Mapper 接口 (sms_task)
 *
 * @author Generated
 */
@Mapper
public interface SmsTaskMapper extends BaseMapper<SmsTask> {

    /**
     * 分页查询任务列表（条件见 XML）
     */
    @AddDataAuth
    IPage<SmsTask> selectTaskPage(IPage<SmsTask> page, @Param("query") SmsTaskListQueryParam query);
}

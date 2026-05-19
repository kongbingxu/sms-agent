package com.br.sms.agentcommon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.br.sms.agentcommon.dto.StrategyListQueryParam;
import com.br.sms.agentcommon.entity.SmsStrategy;
import com.br.sms.agentcommon.mysqlInterceptor.AddDataAuth;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 策略配置表 Mapper 接口 (sms_strategy)，表含 api_code 支持数据权限
 *
 * @author Generated
 */
@Mapper
public interface SmsStrategyMapper extends BaseMapper<SmsStrategy> {

    /**
     * 分页查询策略列表（仅 is_delete=0），条件见 XML；需 Controller 配合 @AddDataAuthBusiness
     */
    @AddDataAuth
    IPage<SmsStrategy> selectStrategyPage(IPage<SmsStrategy> page, @Param("query") StrategyListQueryParam query);

    /**
     * 不分页查询有效策略（is_effective=1），可选 apicodes/apiCode 筛选；需 Controller 配合 @AddDataAuthBusiness
     */
    @AddDataAuth
    List<SmsStrategy> selectEffectiveOptions(@Param("apicodes") List<String> apicodes, @Param("apiCode") String apiCode);
}

package com.br.sms.agentcommon.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.br.sms.agentcommon.entity.SmsApiCodeConfig;
import com.br.sms.agentcommon.mysqlInterceptor.AddDataAuth;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 商户配置表 Mapper 接口（表含 api_code，支持数据权限）
 *
 * @author Generated
 */
@Mapper
public interface SmsApiCodeConfigMapper extends BaseMapper<SmsApiCodeConfig> {

    /**
     * 查询商户列表（仅 is_delete=0），可选 apicodes 过滤；需 Controller 配合 @AddDataAuthBusiness
     */
    @AddDataAuth
    List<SmsApiCodeConfig> selectMerchantList(@Param("apicodes") List<String> apicodes);
}

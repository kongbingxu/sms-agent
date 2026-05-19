package com.br.sms.agentcommon.dto;

import lombok.Data;

/**
 * 策略列表查询条件（供 Mapper 分页查询使用，含 api_code 表需配合数据权限）
 */
@Data
public class StrategyListQueryParam {

    private String apiCode;
    private String keyword;
}

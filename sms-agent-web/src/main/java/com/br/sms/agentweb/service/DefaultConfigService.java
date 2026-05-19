package com.br.sms.agentweb.service;

import com.br.sms.agentweb.dto.DefaultConfigBatchUpdateDTO;
import com.br.sms.agentweb.dto.DefaultConfigVO;

import java.util.List;

/**
 * 默认配置服务（sms_agent_default_config 表）
 */
public interface DefaultConfigService {

    /**
     * 查询全部默认配置（is_delete=0）
     */
    List<DefaultConfigVO> list();

    /**
     * 按 key 批量更新 value（key 必须已存在，不新增行）
     *
     * @return 更新成功后的全量列表
     */
    List<DefaultConfigVO> batchUpdateByKey(DefaultConfigBatchUpdateDTO dto);
}

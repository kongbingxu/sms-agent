package com.br.sms.agentweb.service;

import com.br.sms.agentcommon.common.PageResult;
import com.br.sms.agentweb.dto.MerchantConfigVO;
import com.br.sms.agentweb.dto.MerchantCreateDTO;
import com.br.sms.agentweb.dto.MerchantListQueryDTO;
import com.br.sms.agentweb.dto.MerchantUpdateDTO;
import com.br.sms.agentweb.dto.MerchantVO;

import java.util.List;

/**
 * 商户服务接口
 *
 * @author Generated
 */
public interface MerchantService {

    /**
     * 查询商户列表（未删除），用于策略列表「全部商户」下拉、新建策略「商户名称」下拉
     *
     * @param apicodes 可选，当前用户有权限的 api_code 集合；传则只返回该集合内商户（权限隔离），不传则返回全部
     * @return 商户列表，含 id、api_code、merchant_name
     */
    List<MerchantVO> list(List<String> apicodes);

    /**
     * 分页查询商户配置列表（未删除），用于商户管理列表，含 cid
     *
     * @param queryDTO 分页参数 current、size
     * @return 分页结果，records 含 id、apiCode、cid、merchantName
     */
    PageResult<MerchantConfigVO> listConfig(MerchantListQueryDTO queryDTO);

    /**
     * 新建商户
     *
     * @param createDTO 入参
     * @return 新建后的商户配置 VO
     */
    MerchantConfigVO create(MerchantCreateDTO createDTO);

    /**
     * 按主键查询商户（供编辑弹窗展示）
     *
     * @param id 主键
     * @return 商户配置 VO
     */
    MerchantConfigVO getById(Long id);

    /**
     * 更新商户（仅更新商户名称）
     *
     * @param id        主键
     * @param updateDTO 入参
     */
    void update(Long id, MerchantUpdateDTO updateDTO);
}

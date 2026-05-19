package com.br.sms.agentweb.service;

import com.br.sms.agentcommon.common.PageResult;
import com.br.sms.agentweb.dto.StrategyCreateDTO;
import com.br.sms.agentweb.dto.StrategyQueryDTO;
import com.br.sms.agentweb.dto.StrategyVO;

import java.util.List;

/**
 * 策略服务接口
 *
 * @author Generated
 */
public interface StrategyService {

    /**
     * 查询策略列表（仅 is_delete=0，支持关键词、商户、分页、按更新时间倒序）
     */
    PageResult<StrategyVO> list(StrategyQueryDTO queryDTO);

    /**
     * 查询策略详情
     */
    StrategyVO getByStrategyCode(String strategyCode);

    /**
     * 查询源策略选项：同 api_code 且 is_effective=1（有效策略），供「复制已有策略」下拉使用
     *
     * @param apiCode 商户ID，必填
     * @return 策略列表（不含商户名）
     */
    List<StrategyVO> listSourceOptions(String apiCode);

    /**
     * 不分页查询有效策略列表，供「新建任务」短信交互策略下拉等使用
     *
     * @param apicodes 可选，当前用户有权限的 api_code 集合；传则只返回该集合内策略（权限隔离），不传则全部
     * @param apiCode  可选，单商户筛选；与 apicodes 同时传时以 apicodes 为准
     * @return 有效策略列表（is_effective=1），含商户名称，按 update_time 倒序
     */
    List<StrategyVO> listEffectiveOptions(List<String> apicodes, String apiCode);

    /**
     * 创建策略
     */
    StrategyVO create(StrategyCreateDTO createDTO);

    /**
     * 生成策略编号，格式：SmsStrategy + yyyyMMddHHmmss + 4位随机数字（如 SmsStrategy202602261435223333）
     * 前端先调此接口获取编号，再在创建策略时上送
     *
     * @return 策略编号
     */
    String generateStrategyCode();
}

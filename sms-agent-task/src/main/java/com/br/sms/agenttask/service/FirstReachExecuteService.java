package com.br.sms.agenttask.service;

import com.br.sms.agentcommon.entity.SmsCase;
import com.br.sms.agentcommon.entity.SmsTask;
import com.br.sms.agentcommon.entity.SmsTemplate;

/**
 * 首次触达执行服务：单任务链路（策略→配置→模板→案例→发送→落库）。
 */
public interface FirstReachExecuteService {

    /**
     * 执行指定任务的首次触达。
     *
     * @param task 任务实体
     */
    void execute(SmsTask task);
}

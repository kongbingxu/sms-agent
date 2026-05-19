package com.br.sms.agentcommon.service;

import com.br.sms.agentcommon.entity.SmsSession;
import com.br.sms.agentcommon.entity.SmsTask;

/**
 * 对话总结服务：批量 Job 与终止单条时生成会话摘要并落库。
 *
 * @author Generated
 */
public interface ConversationSummaryService {

    /**
     * 处理单个任务：查询其下所有会话，对有用户回复的会话生成摘要并写入 sms_session.summary，
     * 最后将任务状态更新为已总结摘要(5)。
     *
     * @param task 状态为已完成(3)的任务
     */
    void processTask(SmsTask task);

    /**
     * 单条处理：仅对当前会话生成摘要并写入 sms_session.summary，不修改任务状态。
     * 用于【案件管理】点击【终止】后同步调用。
     *
     * @param session 会话（需已存在且 task_id、case_id 有效）
     */
    void processSessionForTerminate(SmsSession session);
}

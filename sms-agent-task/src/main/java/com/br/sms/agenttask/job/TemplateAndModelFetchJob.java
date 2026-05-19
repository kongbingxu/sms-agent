package com.br.sms.agenttask.job;

import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agenttask.service.TemplateSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.shardingsphere.elasticjob.api.ShardingContext;
import org.apache.shardingsphere.elasticjob.simple.job.SimpleJob;
import org.springframework.stereotype.Component;

/**
 * 获取模板与模型作业（Elastic-Job）：按商户从短信引擎拉取模板列表并同步，再调用 LLM 获取模型列表并落库。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TemplateAndModelFetchJob implements SimpleJob {

    private final TemplateSyncService templateSyncService;
    private final AlarmApiClient alarmClient;

    @Override
    public void execute(ShardingContext shardingContext) {
        try {
            templateSyncService.syncAll();
        } catch (Exception e) {
            String errorMsg = "获取模板与模型 Job 执行异常";
            alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "定时任务执行异常", AlarmSendCodeEnum.JOB_EXECUTION_ERROR.getCode());
        }
    }
}

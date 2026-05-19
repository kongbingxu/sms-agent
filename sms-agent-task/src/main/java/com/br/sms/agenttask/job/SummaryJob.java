package com.br.sms.agenttask.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.common.enums.TaskStatusEnum;
import com.br.sms.agentcommon.entity.SmsTask;
import com.br.sms.agentcommon.mapper.SmsTaskMapper;
import com.br.sms.agentcommon.service.ConversationSummaryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.shardingsphere.elasticjob.api.ShardingContext;
import org.apache.shardingsphere.elasticjob.simple.job.SimpleJob;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 对话总结作业（Elastic-Job）：每小时执行；查询 status=已完成(3) 的任务，
 * 对其下会话生成摘要并在同一线程池任务内顺序执行营销结果回调，最后将任务置为已总结摘要(5)。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SummaryJob implements SimpleJob {

    private final SmsTaskMapper taskMapper;
    private final ConversationSummaryService conversationSummaryService;
    private final AlarmApiClient alarmClient;

    @Override
    public void execute(ShardingContext shardingContext) {
        List<SmsTask> tasks = taskMapper.selectList(
                new LambdaQueryWrapper<SmsTask>()
                        .eq(SmsTask::getStatus, TaskStatusEnum.COMPLETED.getCode())
                        .eq(SmsTask::getIsDelete, 0));
        for (SmsTask task : tasks) {
            try {
                conversationSummaryService.processTask(task);
            } catch (Exception e) {
                String errorMsg = String.format("对话总结任务执行异常 taskId: %s", task.getId());
                alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "对话总结任务异常", AlarmSendCodeEnum.JOB_EXECUTION_ERROR.getCode());
            }
        }
    }
}

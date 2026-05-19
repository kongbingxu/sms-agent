package com.br.sms.agenttask.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentcommon.common.enums.TaskStatusEnum;
import com.br.sms.agentcommon.entity.SmsTask;
import com.br.sms.agentcommon.mapper.SmsTaskMapper;
import com.br.sms.agenttask.service.FirstReachExecuteService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.shardingsphere.elasticjob.api.ShardingContext;
import org.apache.shardingsphere.elasticjob.simple.job.SimpleJob;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 首次触达作业（Elastic-Job）：每 1 分钟执行；先收尾过期任务，再处理时间窗口内的待启动任务。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FirstReachJob implements SimpleJob {

    private final SmsTaskMapper taskMapper;
    private final FirstReachExecuteService firstReachExecuteService;
    private final AlarmApiClient alarmClient;

    @Override
    public void execute(ShardingContext shardingContext) {
        try {
            expireRunningTasksPastEndTime();
            List<SmsTask> tasks = findTasksInWindow();
            for (SmsTask task : tasks) {
                try {
                    firstReachExecuteService.execute(task);
                } catch (Exception e) {
                    String errorMsg = String.format("首次触达任务执行异常，taskId: %s", task.getId());
                    alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "首次触达任务异常", AlarmSendCodeEnum.JOB_EXECUTION_ERROR.getCode());
                }
            }
        } catch (Exception e) {
            String errorMsg = "首次触达 Job 执行异常";
            alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "定时任务执行异常", AlarmSendCodeEnum.JOB_EXECUTION_ERROR.getCode());
        }
    }

    private void expireRunningTasksPastEndTime() {
        LocalDateTime now = LocalDateTime.now();
        LambdaUpdateWrapper<SmsTask> update = new LambdaUpdateWrapper<>();
        update.in(SmsTask::getStatus, TaskStatusEnum.NOT_STARTED.getCode(), TaskStatusEnum.RUNNING.getCode())
                .lt(SmsTask::getEndTime, now)
                .set(SmsTask::getStatus, TaskStatusEnum.COMPLETED.getCode())
                .set(SmsTask::getUpdateTime, now);
        taskMapper.update(null, update);
    }

    private List<SmsTask> findTasksInWindow() {
        LocalDateTime now = LocalDateTime.now();
        LambdaQueryWrapper<SmsTask> query = new LambdaQueryWrapper<>();
        query.in(SmsTask::getStatus, TaskStatusEnum.NOT_STARTED.getCode(), TaskStatusEnum.RUNNING.getCode())
                .le(SmsTask::getStartTime, now)
                .ge(SmsTask::getEndTime, now);
        return taskMapper.selectList(query);
    }
}

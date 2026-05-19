package com.br.sms.agentcommon.util;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.br.sms.agentcommon.entity.SmsSession;
import com.br.sms.agentcommon.mapper.SmsSessionMapper;

import java.util.List;

/**
 * 按任务查询会话时的 id 升序游标分页，避免单次加载全量会话导致内存压力。
 */
public final class SmsSessionByTaskPager {

    /** 单批最大条数（与业务约定一致） */
    public static final int PAGE_SIZE = 2000;

    private SmsSessionByTaskPager() {
    }

    /**
     * 查询下一页：同一 task_id、未删除，按 id 升序；{@code lastIdExclusive} 为 null 时从最小 id 起。
     */
    public static List<SmsSession> selectAscIdPage(SmsSessionMapper sessionMapper, Long taskId,
                                                   Long lastIdExclusive) {
        LambdaQueryWrapper<SmsSession> wrapper = new LambdaQueryWrapper<SmsSession>()
                .eq(SmsSession::getTaskId, taskId)
                .eq(SmsSession::getIsDelete, 0)
                .orderByAsc(SmsSession::getId);
        if (lastIdExclusive != null) {
            wrapper.gt(SmsSession::getId, lastIdExclusive);
        }
        wrapper.last("LIMIT " + PAGE_SIZE);
        return sessionMapper.selectList(wrapper);
    }
}

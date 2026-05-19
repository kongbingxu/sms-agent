package com.br.sms.agentcommon.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 统一管理线程池名称枚举类
 * =========================================================================
 * 🔥 重要：线程池命名规范 🔥
 * =========================================================================
 * 统一命名格式：{业务名称}_{apiCode}
 * 命名要求：
 * 1. name为全小写字母，单词间用下划线分隔
 * 2. 业务名称要清晰表达功能用途
 * 3. 避免使用缩写，保持可读性
 * =========================================================================
 */
@Getter
@AllArgsConstructor
public enum ThreadPoolNameEnum {

    FIRST_REACH_EXECUTE(1, "first_reach_execute", "首次触达执行线程池"),
    CASE_IMPORT_LOCATION(2, "case_import_location", "案件导入归属地查询线程池"),
    CONVERSATION_SUMMARY(3, "conversation_summary", "对话总结按会话处理线程池"),
    ;

    private final Integer order;
    private final String name;
    private final String desc;
}

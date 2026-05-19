package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * 任务状态枚举
 * 
 * @author Generated
 */
@Getter
public enum TaskStatusEnum {

    /**
     * 未启动
     */
    NOT_STARTED(1, "未启动"),

    /**
     * 运行中
     */
    RUNNING(2, "运行中"),

    /**
     * 已完成
     */
    COMPLETED(3, "已完成"),

    /**
     * 执行失败（如首次触达根据策略找不到初始模板）
     */
    EXECUTION_FAILED(4, "执行失败"),

    /**
     * 已总结摘要（对话总结 Job 处理完成后更新）
     */
    SUMMARY_DONE(5, "已总结摘要");

    private final Integer code;
    private final String desc;

    TaskStatusEnum(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static TaskStatusEnum getByCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (TaskStatusEnum status : values()) {
            if (status.getCode().equals(code)) {
                return status;
            }
        }
        return null;
    }
}

package com.br.sms.agentcommon.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 告警发送码枚举。SRE 按 code 配置钉钉告警频率与压制策略。
 * <p>
 * 数字区间约定（首位越小越重要）：
 * <ul>
 *   <li>1xxxx - 需立即关注（全局异常、业务阻断）</li>
 *   <li>2xxxx - 页面/接口操作异常</li>
 *   <li>3xxxx - 任务调度异常</li>
 *   <li>4xxxx - 外部/三方接口调用异常（可配置压制）</li>
 *   <li>5xxxx - 中间件/基础设施异常</li>
 * </ul>
 *
 * @author sms-agent
 */
@Getter
@AllArgsConstructor
public enum AlarmSendCodeEnum {

    // ========== 1xxxx 需立即关注 ==========
    /** 全局未捕获异常（Controller 层） */
    GLOBAL_EXCEPTION("10001", "全局未捕获异常"),

    // ========== 2xxxx 页面/接口操作 ==========
    /** 编排保存、规则生成、打标、JSON 序列化等页面或接口操作失败 */
    WEB_OPERATION_ERROR("20001", "页面/接口操作异常"),

    // ========== 3xxxx 任务调度 ==========
    /** 定时任务执行异常（首次触达、对话总结、获取模板等 Job） */
    JOB_EXECUTION_ERROR("30001", "定时任务执行异常"),
    /** 模板/模型同步失败 */
    TEMPLATE_SYNC_ERROR("30002", "模板/模型同步异常"),

    // ========== 4xxxx 接口调用（可压制） ==========
    /** 短信引擎调用异常（含发送、模板列表等） */
    SMS_ENGINE_ERROR("40001", "短信引擎调用异常"),
    /** LLM 调用异常（总结、打标、规则生成、决策等） */
    LLM_INVOKE_ERROR("40002", "LLM调用异常"),
    /** 三方接口调用异常（如用户中心登录） */
    THIRD_PARTY_API_ERROR("40003", "三方接口调用异常"),
    /** 下游接口重试耗尽（统一在 RetryAspect 告警） */
    RETRY_EXHAUSTED("40004", "接口异常重试耗尽"),

    // ========== 5xxxx 中间件 ==========
    /** RocketMQ 消费异常 */
    ROCKETMQ_CONSUMER_ERROR("50001", "RocketMQ消费异常"),
    ;

    /** 告警码，SRE 据此配置策略 */
    private final String code;
    /** 描述 */
    private final String message;
}

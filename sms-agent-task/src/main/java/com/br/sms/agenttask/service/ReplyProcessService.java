package com.br.sms.agenttask.service;

/**
 * 用户回复异步处理服务（消费 MQ 后：校验、LLM 决策、发送短信、落库）
 *
 * @author Generated
 */
public interface ReplyProcessService {

    /**
     * 根据 MQ 消息体处理一条用户回复：校验状态、LLM 决策、发送回复短信、更新会话。
     * 无返回值；校验失败或异常在子方法内打日志并告警，仅抛异常时由消费端重投。
     *
     * @param msgBody JSON：{@code messageId}、{@code idempotentKey}；兼容历史纯数字 messageId 串
     */
    void process(String msgBody);
}

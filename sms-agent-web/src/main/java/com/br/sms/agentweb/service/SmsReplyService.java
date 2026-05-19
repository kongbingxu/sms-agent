package com.br.sms.agentweb.service;

import com.br.sms.agentweb.dto.UserReplyCallbackDTO;

/**
 * 用户回复（接收短信引擎回调）服务
 *
 * @author Generated
 */
public interface SmsReplyService {

    /**
     * 接收用户回复：校验 requestId/replyContent；按发送消息反查 session；落库接收消息；可选更新会话与发延时 MQ。
     * <p>由 Controller 使用 {@link UserReplyCallbackDTO} 接参并完成 JSON 反序列化；非法 JSON 不会进入本方法。</p>
     *
     * @param dto 回调入参（可为 null，如空 body）
     * @return 引擎约定字符串：{@code success} 表示已按规则处理；{@code failure} 表示校验未通过等
     */
    String receiveUserReply(UserReplyCallbackDTO dto);
}

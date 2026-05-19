package com.br.sms.agentweb.controller;

import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import com.br.sms.agentweb.dto.SendStatusCallbackDTO;
import com.br.sms.agentweb.dto.UserReplyCallbackDTO;
import com.br.sms.agentweb.service.SmsReplyService;
import com.br.sms.agentweb.service.SmsSendStatusCallbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 短信引擎回调统一入口（发送状态回调、用户回复回调）
 *
 * @author Generated
 */
@Tag(name = "短信引擎回调", description = "发送状态回调、用户回复回调（由短信引擎调用）")
@RestController
@RequestMapping("/api/sms")
@RequiredArgsConstructor
public class SmsEngineCallbackController {

    private static final String ALARM_TITLE = "短信引擎回调异常";

    private final SmsSendStatusCallbackService smsSendStatusCallbackService;
    private final SmsReplyService smsReplyService;
    private final AlarmApiClient alarmApiClient;

    /**
     * 接收发送状态回调
     * <p>短信引擎在短信发送状态变更后调用此接口，本系统根据 requestId 更新 sms_message.send_status 与 sms_session.status。</p>
     */
    @Operation(summary = "发送状态回调", description = "短信引擎在发送状态变更后调用，本系统根据 requestId 更新 send_status 与 session.status")
    @PostMapping("/callback/send-status")
    public String sendStatus(@Valid @RequestBody SendStatusCallbackDTO dto) {
        try {
            smsSendStatusCallbackService.processSendStatusCallback(dto);
            return "success";
        } catch (Exception e) {
            String alarmContent = String.format("[发送状态回调] 处理异常 requestId=%s, error=%s",
                    dto != null ? dto.getRequestId() : null, e.getMessage());
            alarmApiClient.sendAlarm(alarmContent, ALARM_TITLE, AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
            return "failure";
        }
    }

    /**
     * 接收用户回复
     * <p>短信引擎在用户回复短信后调用此接口，本系统落库并发送延时 MQ。</p>
     */
    @Operation(summary = "用户回复回调", description = "短信引擎在用户回复短信后调用，本系统落库并发送延时 MQ")
    @PostMapping("/reply/receive")
    public String receiveReply(@RequestBody UserReplyCallbackDTO dto) {
        try {
            return smsReplyService.receiveUserReply(dto);
        } catch (Exception e) {
            String alarmContent = String.format("[用户回复回调] 处理异常 requestId=%s, error=%s",
                    dto != null ? dto.getRequestId() : null, e.getMessage());
            alarmApiClient.sendAlarm(alarmContent, ALARM_TITLE, AlarmSendCodeEnum.SMS_ENGINE_ERROR.getCode());
            return "failure";
        }
    }
}

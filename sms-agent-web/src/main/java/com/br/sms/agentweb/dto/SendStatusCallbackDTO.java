package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 发送状态回调入参（短信引擎调用发送状态回调接口）
 *
 * @author Generated
 */
@Schema(description = "发送状态回调入参：requestId、渠道/用户发送结果、notifyReport 等")
@Data
public class SendStatusCallbackDTO {

    @Schema(description = "请求ID")
    @NotBlank(message = "请求ID不能为空")
    private String requestId;

    @Schema(description = "系统ID")
    private Integer systemId;

    @Schema(description = "渠道ID")
    private Integer channelId;

    @Schema(description = "渠道发送时间")
    private String sendChannelTime;

    @Schema(description = "渠道发送结果，OK 表示渠道发送成功")
    private String sendChannelResult;

    @Schema(description = "渠道发送结果码")
    private Integer sendChannelResultKey;

    @Schema(description = "创建时间")
    private String createAt;

    @Schema(description = "发送条数")
    private Integer sendNum;

    @Schema(description = "厂商条数")
    private Integer sendVendorNum;

    @Schema(description = "客户发送条数")
    private Integer customerSendNum;

    @Schema(description = "回执上报信息")
    @Valid
    private NotifyReport notifyReport;

    /**
     * 回执上报信息（用户侧触达结果等）
     */
    @Schema(description = "回执上报：messageId、sendUserResult、sendUserTime、reportTime")
    @Data
    public static class NotifyReport {
        @Schema(description = "消息ID")
        private String messageId;
        @Schema(description = "用户接收时间")
        private String sendUserTime;
        @Schema(description = "上报时间")
        private String reportTime;
        @Schema(description = "用户接收结果，Success 表示用户接收成功")
        private String sendUserResult;
        @Schema(description = "用户接收结果码")
        private Integer sendUserResultKey;
    }
}

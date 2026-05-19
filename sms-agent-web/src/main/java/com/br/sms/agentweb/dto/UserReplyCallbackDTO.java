package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 用户回复回调入参（短信引擎调用接收用户回复接口）
 *
 * @author Generated
 */
@Schema(description = "用户回复回调 JSON 解析用（仅 requestId、replyContent 为必填；apiCode/replyTime 可选）")
@Data
public class UserReplyCallbackDTO {

    @Schema(description = "商户ID api_code（可选；无发送消息时可从入参补充）")
    private String apiCode;

    @Schema(description = "请求ID（必填，与发送短信时 requestId 一致）")
    private String requestId;

    @Schema(description = "回复内容（必填）")
    private String replyContent;

    @Schema(description = "回复时间（可选，格式 yyyy-MM-dd HH:mm:ss；非法或缺失时服务端用当前时间）")
    private String replyTime;
}

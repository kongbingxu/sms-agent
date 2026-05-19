package com.br.sms.agentweb.controller;

import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentweb.dto.UserReplyCallbackDTO;
import com.br.sms.agentweb.service.SmsReplyService;
import com.br.sms.agentweb.service.SmsSendStatusCallbackService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 客户回复接口测试（POST /api/sms/reply/receive，入参 UserReplyCallbackDTO）
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, classes = {
        SmsEngineCallbackController.class,
        com.br.sms.agentweb.config.GlobalExceptionHandler.class,
        org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration.class,
        org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration.class,
        org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration.class
})
@AutoConfigureMockMvc
class SmsReplyControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AlarmApiClient alarmApiClient;

    @MockitoBean
    private SmsSendStatusCallbackService smsSendStatusCallbackService;

    @MockitoBean
    private SmsReplyService smsReplyService;

    private static String validBody() {
        return "{\"apiCode\":\"3700001\",\"requestId\":\"REQ_SNOWFLAKE_001\",\"replyContent\":\"好的，我知道了\",\"replyTime\":\"2026-02-28 14:30:00\"}";
    }

    @Test
    @DisplayName("正常：Service 返回 success")
    void receive_success() throws Exception {
        when(smsReplyService.receiveUserReply(any(UserReplyCallbackDTO.class))).thenReturn("success");

        mockMvc.perform(post("/api/sms/reply/receive")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isOk())
                .andExpect(content().string("success"));
        verify(smsReplyService).receiveUserReply(argThat(d -> "REQ_SNOWFLAKE_001".equals(d.getRequestId())
                && "好的，我知道了".equals(d.getReplyContent())));
    }

    @Test
    @DisplayName("业务失败：Service 返回 failure")
    void receive_failure() throws Exception {
        when(smsReplyService.receiveUserReply(any(UserReplyCallbackDTO.class))).thenReturn("failure");

        mockMvc.perform(post("/api/sms/reply/receive")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody()))
                .andExpect(status().isOk())
                .andExpect(content().string("failure"));
    }

    @Test
    @DisplayName("缺少必填时 Service 返回 failure，仍 200 + failure")
    void receive_missingFields_serviceReturnsFalse() throws Exception {
        String body = "{\"apiCode\":\"3700001\"}";
        when(smsReplyService.receiveUserReply(any(UserReplyCallbackDTO.class))).thenReturn("failure");

        mockMvc.perform(post("/api/sms/reply/receive")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(content().string("failure"));
    }
}

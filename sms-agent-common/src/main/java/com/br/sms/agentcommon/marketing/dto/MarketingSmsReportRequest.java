package com.br.sms.agentcommon.marketing.dto;

import lombok.Data;

import java.util.List;

/**
 * 营销侧交互结果上报请求体（POST smsReport/report）。
 */
@Data
public class MarketingSmsReportRequest {

    private String apiCode;

    private String sendTo;

    private String requestId;

    private Integer sendNum;

    private MarketingSmsReportContent content;

    @Data
    public static class MarketingSmsReportContent {

        private String strategyId;

        private String strategyName;

        private List<MarketingSmsReportChatItem> chatHistory;
    }

    @Data
    public static class MarketingSmsReportChatItem {

        private String role;

        private Long timestamp;

        private String content;
    }
}

package com.br.sms.agentweb.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户与商户 apicode 绑定（展示）
 *
 * @author Generated
 */
@Data
public class UserApicodeVO {

    private Long id;

    private Long userId;

    private String apiCode;

    private String extend;

    private String createEn;

    private String updateEn;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}

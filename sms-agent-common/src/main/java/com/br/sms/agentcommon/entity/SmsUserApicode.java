package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户 apicode 关系表 (sms_user_apicode)
 *
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_user_apicode")
public class SmsUserApicode extends BaseEntity {

    /**
     * 用户 id（用户中心）
     */
    private Long userId;

    /**
     * apicode（表字段 LONGTEXT，可为 JSON 或多值）
     */
    private String apiCode;

    /**
     * 扩展字段
     */
    private String extend;

    /**
     * 创建人-用户名
     */
    private String createEn;

    /**
     * 更新人-用户名
     */
    private String updateEn;
}

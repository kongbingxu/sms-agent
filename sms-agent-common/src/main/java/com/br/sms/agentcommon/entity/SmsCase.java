package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 案件表 (sms_case)
 *
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_case")
public class SmsCase extends BaseEntity {

    /**
     * 商户ID
     */
    private String apiCode;

    /**
     * 任务ID
     */
    private Long taskId;

    /**
     * 外呼侧请求流水号
     */
    private String requestId;

    /**
     * 加密方式
     */
    private String encrypt;

    /**
     * 案件编号（外部系统编号）
     */
    private String caseNo;

    /**
     * 手机号
     */
    private String phone;

    /**
     * 原文手机号
     */
    private String orgPhone;

    /**
     * 运营商（0-未知，1-移动，2-联通，3-电信）
     */
    private Integer telOpt;

    /**
     * 运营商名称
     */
    private String telOptName;

    /**
     * 省份
     */
    private String province;

    /**
     * 归属地
     */
    private String regLocation;

    /**
     * 外呼侧通话小计
     */
    private String callSummary;

    /**
     * 案件变量（JSON格式，如：{customer_name, amount, overdue_days等}）
     */
    private String variables;

    /**
     * 案件状态（0-待处理，4-手动终止，10-数据异常，11-处理完成）
     */
    private Integer status;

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

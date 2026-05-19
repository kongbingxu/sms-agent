package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 消息表
 *
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_message")
public class SmsMessage extends BaseEntity {

    /**
     * 商户ID（apicode）
     */
    private String apiCode;

    /**
     * 手机号
     */
    private String phone;

    /**
     * 任务ID（冗余字段）
     */
    private Long taskId;

    /**
     * 会话ID
     */
    private Long sessionId;

    /**
     * 请求ID（冗余字段，便于查询）
     */
    private String requestId;

    /**
     * 当前处于第几轮
     */
    private Integer round;

    /**
     * 消息类型（1-发送，2-接收）
     */
    private Integer messageType;

    /**
     * 消息内容（实际发送/接收的短信内容）
     */
    private String content;

    /**
     * 模板ID（发送消息时使用的模板，来自下游短信引擎，表字段 engine_template_id）
     */
    @TableField("engine_template_id")
    private Long engineTemplateId;

    /**
     * AI决策思考过程（JSON格式，包含thought、selected_template、variables、confidence等）
     */
    private String llmThought;

    /**
     * 发送状态（0-待发送，1-发送成功，2-触达成功，3-发送失败，4-触达失败）
     */
    private Integer sendStatus;

    /**
     * 短信引擎接口返回值（JSON）
     */
    private String sendResult;

    /**
     * 发送状态回调内容（JSON）
     */
    private String callbackResult;

    /**
     * 发送时间
     */
    private LocalDateTime sendTime;

    /**
     * 接收消息回复链路状态（0-待聚合，1-已聚合）；仅 message_type=接收 使用
     */
    @TableField("receive_status")
    private Integer receiveStatus;

    /**
     * 接收用户回复接口内容（JSON）
     */
    private String receiveResult;

    /**
     * 接收时间
     */
    private LocalDateTime receiveTime;

    /**
     * 扩展字段
     */
    private String extend;
}

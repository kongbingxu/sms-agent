package com.br.sms.agentcommon.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.br.sms.agentcommon.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Agent 编排配置快照表（版本历史）
 * snapshot 字段为 JSON：含 agentConfig（编排主表快照）、templateTagBindings（候选回复池勾选及标签）
 *
 * @author Generated
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sms_agent_config_snapshot")
public class SmsAgentConfigSnapshot extends BaseEntity {

    /**
     * Agent 编排配置 ID
     */
    @TableField("agent_config_id")
    private Long agentConfigId;

    /**
     * 版本号（该 Agent 下每次保存递增）
     */
    @TableField("version_no")
    private Integer versionNo;

    /**
     * 配置快照 JSON。含 agentConfig、promptRoutes、templateTagBindings
     */
    private String snapshot;

    /**
     * 版本备注（保存时前端传入，如「初始发布」「调整了 Prompt 模板」）
     */
    private String remark;

    /**
     * 是否当前生效 0:否 1:是（同 agent_config_id 下仅一条为 1）
     */
    @TableField("is_effective")
    private Integer isEffective;

    /**
     * 扩展字段
     */
    private String extend;

    /**
     * 创建人-用户名
     */
    @TableField("create_en")
    private String createEn;

    /**
     * 更新人-用户名
     */
    @TableField("update_en")
    private String updateEn;
}

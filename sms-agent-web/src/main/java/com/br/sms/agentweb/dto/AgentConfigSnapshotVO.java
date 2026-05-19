package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 编排快照列表项 VO（版本历史展示，不含大字段 snapshot）
 *
 * @author Generated
 */
@Schema(description = "编排快照版本：id、版本号、备注、时间、是否当前生效、操作人")
@Data
public class AgentConfigSnapshotVO {

    @Schema(description = "快照主键ID")
    private Long id;

    @Schema(description = "Agent 编排配置ID")
    private Long agentConfigId;

    @Schema(description = "版本号，同 agent_config_id 下递增")
    private Integer versionNo;

    @Schema(description = "版本备注")
    private String remark;

    @Schema(description = "是否当前生效 0-否 1-是")
    private Integer isEffective;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "创建人-用户名")
    private String createEn;
}

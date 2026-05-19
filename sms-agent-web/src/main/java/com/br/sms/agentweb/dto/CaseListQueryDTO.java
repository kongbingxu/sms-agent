package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 案件列表查询 DTO（taskId 来自路径）
 *
 * @author Generated
 */
@Schema(description = "案件列表查询：联系电话、案件编号、案件状态、分页")
@Data
public class CaseListQueryDTO {

    @Schema(description = "联系电话，精确")
    private String phone;

    @Schema(description = "案件编号，精确，如 CASE-2024-00001")
    private String caseNo;

    @Schema(description = "案件状态，0-待处理 1-待回复 2-交互中 3-触达失败 4-手动终止 10-数据异常 11-处理完成")
    private Integer status;

    @Schema(description = "当前页码")
    private Long current = 1L;

    @Schema(description = "每页大小")
    private Long size = 10L;
}

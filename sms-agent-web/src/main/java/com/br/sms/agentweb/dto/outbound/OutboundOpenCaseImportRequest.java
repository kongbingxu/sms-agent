package com.br.sms.agentweb.dto.outbound;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 外呼开放接口：批量案件导入请求体
 */
@Schema(description = "外呼侧批量案件导入入参")
@Data
public class OutboundOpenCaseImportRequest {

    @Schema(description = "本系统任务 ID")
    @NotBlank(message = "taskId不能为空")
    private String taskId;

    @Schema(description = "案件列表，1～500 条")
    @NotNull(message = "caseList不能为空")
    @NotEmpty(message = "caseList不能为空")
    @Size(min = 1, max = 500, message = "caseList长度须在1～500之间")
    @Valid
    private List<OutboundOpenCaseItemDTO> caseList;
}

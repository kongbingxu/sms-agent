package com.br.sms.agentweb.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 案件变量查看 VO（只读）
 *
 * @author Generated
 */
@Schema(description = "案件变量查看，只读，JSON 格式")
@Data
public class CaseVariablesVO {

    @Schema(description = "案件变量 JSON，如 customer_name、amount、overdue_days 等")
    private String variables;
}

package com.br.sms.agentcommon.util;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 模板变量校验并填充结果：变量值为空、变量与模板所需不一致、填充不完全的校验及单次填充。
 *
 * @author Generated
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ValidationFillResult {

    /** 是否全部通过 */
    private boolean success;
    /** 通过时的填充后内容；未通过时为 null */
    private String filledContent;
    /** 未通过时的失败原因（用于 log.warn / 告警文案） */
    private String failReason;
}

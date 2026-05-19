package com.br.sms.agentweb.util;

import com.br.sms.agentcommon.context.ThreadContextInfo;

/**
 * Web 层审计字段：当前请求用户英文名（create_en / update_en）
 */
public final class AuditUserNames {

    private AuditUserNames() {
    }

    public static String getUserName() {
        return ThreadContextInfo.getUser().getUserName();
    }
}

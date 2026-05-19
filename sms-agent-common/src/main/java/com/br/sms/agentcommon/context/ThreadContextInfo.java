package com.br.sms.agentcommon.context;

import com.br.sms.agentcommon.dto.SmsAgentUserDetail;

/**
 * 线程上下文：当前请求用户信息
 *
 * @author Generated
 */
public class ThreadContextInfo {

    private static final ThreadLocal<SmsAgentUserDetail> user = new ThreadLocal<>();

    public static SmsAgentUserDetail getUser() {
        SmsAgentUserDetail u = user.get();
        if (u != null) {
            return u;
        }
        throw new RuntimeException("没有用户上下文信息");
    }

    public static void setUser(SmsAgentUserDetail userDetail) {
        user.set(userDetail);
    }

    public static void removeUser() {
        user.remove();
    }
}

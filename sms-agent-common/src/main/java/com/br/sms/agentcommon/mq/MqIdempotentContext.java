package com.br.sms.agentcommon.mq;

/**
 * MQ 幂等切面使用的 ThreadLocal 上下文（Tag、api_code）。
 */
public final class MqIdempotentContext {

    private static final ThreadLocal<String> TAG = new ThreadLocal<>();
    private static final ThreadLocal<String> API_CODE = new ThreadLocal<>();

    private MqIdempotentContext() {
    }

    public static void setTag(String tag) {
        TAG.set(tag);
    }

    public static String getTag() {
        return TAG.get();
    }

    public static void setApiCode(String apiCode) {
        API_CODE.set(apiCode);
    }

    public static String getApiCode() {
        return API_CODE.get();
    }

    public static void clear() {
        TAG.remove();
        API_CODE.remove();
    }
}

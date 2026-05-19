package com.br.sms.agentcommon.context;

/**
 * 线程上下文：当前请求的 apiCode（用于数据权限）
 *
 * @author Generated
 */
public class ThreadApicodeInfo {

    private static ThreadLocal<String> data = new ThreadLocal<String>();

    public static String getData() {
        return data.get();
    }

    public static void setData(String apiCode) {
        data.set(apiCode);
    }

    public static void removeData() {
        data.remove();
    }
}

package com.br.sms.agentcommon.common.enums;

import lombok.Getter;

/**
 * 加密/编码模式枚举：plain | md5 | sha256 | log
 *
 * @author Generated
 */
@Getter
public enum EncryptModeEnum {

    /**
     * 明文
     */
    PLAIN("plain", "明文"),

    /**
     * MD5
     */
    MD5("md5", "MD5"),

    /**
     * SHA-256
     */
    SHA256("sha256", "SHA-256"),

    /**
     * log
     */
    LOG("log", "log");

    private final String code;
    private final String desc;

    EncryptModeEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public static EncryptModeEnum getByCode(String code) {
        if (code == null) {
            return null;
        }
        for (EncryptModeEnum mode : values()) {
            if (mode.getCode().equalsIgnoreCase(code)) {
                return mode;
            }
        }
        return null;
    }
}

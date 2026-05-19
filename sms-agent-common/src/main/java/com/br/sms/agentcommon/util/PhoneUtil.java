package com.br.sms.agentcommon.util;

import com.br.sms.agentcommon.cipher.BrCipherMaker;
import com.br.sms.agentcommon.common.enums.EncryptModeEnum;
import com.br.sms.agentcommon.rpcclient.RpcClientProxy;

import java.util.regex.Pattern;

/**
 * 手机号工具类：按加密模式加密/解密手机号。
 *
 * @author Generated
 */
public final class PhoneUtil {

    private static final String TYPE_CELL = "cell";

    /** 中国大陆手机号：11 位，1 开头，第二位 3–9（与常见号段规则一致） */
    private static final Pattern MAINLAND_CHINA_MOBILE = Pattern.compile("^1[3-9]\\d{9}$");

    private PhoneUtil() {
    }

    /**
     * 根据加密模式将明文手机号加密为存储形态。
     * <ul>
     *     <li>{@code log}：使用 {@link BrCipherMaker}，与 {@link #getDecryptedPhone(String, String)} 对称</li>
     *     <li>其他值（含 {@code plain}）：原样返回 {@code plainPhone}</li>
     * </ul>
     *
     * @param plainPhone 明文手机号
     * @param encrypt    加密模式：plain / md5 / sha256 / log（与 EncryptModeEnum 一致）
     * @return 密文或可被存储的字符串
     */
    public static String getEncryptedPhone(String plainPhone, String encrypt) {
        if (plainPhone == null || plainPhone.isBlank()) {
            return plainPhone;
        }
        if (EncryptModeEnum.LOG.getCode().equalsIgnoreCase(encrypt)) {
            return BrCipherMaker.getInstance().encode(plainPhone);
        }
        return plainPhone;
    }

    /**
     * 根据加密模式获取解密后手机号。
     * 与 EncryptModeEnum 匹配：log 使用 {@link BrCipherMaker#decode(String)}；md5 / sha256 走 gRPC；其他（含 plain）直接返回 phone。
     *
     * @param phone   密文或明文手机号
     * @param encrypt 加密模式：plain / md5 / sha256 / log（与 EncryptModeEnum 一致）
     * @return 解密后的手机号；其他情况返回原 phone
     */
    public static String getDecryptedPhone(String phone, String encrypt) {
        if (phone == null || phone.isBlank()) {
            return phone;
        }
        if (EncryptModeEnum.LOG.getCode().equalsIgnoreCase(encrypt)) {
            return BrCipherMaker.getInstance().decode(phone);
        }
        if (EncryptModeEnum.MD5.getCode().equalsIgnoreCase(encrypt)) {
            return RpcClientProxy.decode(phone, TYPE_CELL, "md5", "");
        }
        if (EncryptModeEnum.SHA256.getCode().equalsIgnoreCase(encrypt)) {
            return RpcClientProxy.decode(phone, TYPE_CELL, "sha", "");
        }
        return phone;
    }

    /**
     * 是否为合法的中国大陆手机号（明文）：11 位数字，以 1 开头、第二位为 3–9。
     *
     * @param phone 明文手机号，允许首尾空白（会先 trim）
     * @return 符合规则为 true
     */
    public static boolean isMainlandChinaMobile(String phone) {
        if (phone == null || phone.isBlank()) {
            return false;
        }
        return MAINLAND_CHINA_MOBILE.matcher(phone.trim()).matches();
    }
}

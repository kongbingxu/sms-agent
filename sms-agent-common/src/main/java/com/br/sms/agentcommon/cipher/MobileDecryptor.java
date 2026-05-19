package com.br.sms.agentcommon.cipher;

/**
 * 手机号解密器：将系统传入的原文（如 AES 密文）解密为明文。
 * 用于持久化前得到明文手机号，再经 BrCipherMaker 做 log 加密写入 log_mobile，
 * 或用于给 DTO 的 plainMobile 赋值。
 * <p>
 * 若应用未提供该 Bean，调用方可不解密，plainMobile 留空或与 mobile 一致。
 */

public interface MobileDecryptor {

    /**
     * 解密手机号原文为明文。
     *
     * @param encryptedMobile 系统传入的原文（如 AES 密文）
     * @return 解密后的明文手机号；解密失败或已是明文时可返回原值或 null
     */
    String decrypt(String encryptedMobile);
}

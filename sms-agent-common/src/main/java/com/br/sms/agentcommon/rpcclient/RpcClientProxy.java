package com.br.sms.agentcommon.rpcclient;

import lombok.extern.slf4j.Slf4j;

/**
 * RPC 客户端代理：解密等能力委托给 DecodeGrpcClient。
 *
 * @author Generated
 */
@Slf4j
public class RpcClientProxy {

    /**
     * 解密
     *
     * @param param       密文
     * @param type        类型：cell / id / name
     * @param alogrithm   算法：md5 / sha
     * @param swiftNumber 流水号
     * @return 明文，失败返回 null
     */
    public static String decode(String param, String type, String alogrithm, String swiftNumber) {
        return DecodeGrpcClient.query(param, type, alogrithm, swiftNumber);
    }
}

package com.br.sms.agentcommon.rpcclient;

import com.alibaba.fastjson.JSONObject;
import com.br.grpc.encodemapping.EncodeMappingGrpc;
import com.br.grpc.encodemapping.EncodeRequest;
import com.br.grpc.encodemapping.ResultBean;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import jakarta.annotation.PostConstruct;
import java.util.UUID;

/**
 * 解密 gRPC 客户端：调用加解密服务 query。
 *
 * @author Generated
 */
@Service
@Slf4j
public class DecodeGrpcClient {

    private static String appName;
    private static String appSecretKey;
    private static AlarmApiClient alarmClient;

    @org.springframework.beans.factory.annotation.Autowired
    private AlarmApiClient alarmClientInstance;

    @PostConstruct
    public void init() {
        alarmClient = alarmClientInstance;
    }

    @Value("${otherConfig.encodeMapping.appName:00}")
    public void setAppName(String appName) {
        DecodeGrpcClient.appName = appName;
    }

    @Value("${otherConfig.encodeMapping.appSecretKey:00}")
    public void setAppSecretKey(String appSecretKey) {
        DecodeGrpcClient.appSecretKey = appSecretKey;
    }

    public static String query(String param, String type, String alogrithm, String swiftNumber) {
        if (!"id".equals(type) && !"cell".equals(type) && !"name".equals(type)) {
            log.warn("query type is not exist !!!");
            return null;
        }
        if (!StringUtils.hasText(swiftNumber)) {
            swiftNumber = UUID.randomUUID().toString();
        }
        String result = "";
        ResultBean resultBean = null;
        try {
            JSONObject jsonParam = new JSONObject();
            jsonParam.put("swift_number", swiftNumber);
            jsonParam.put("appName", appName);
            jsonParam.put("appSecretKey", appSecretKey);
            jsonParam.put("key", param);
            jsonParam.put("alogrithm", alogrithm);
            jsonParam.put("type", type);
            EncodeRequest request = EncodeRequest.newBuilder().setParam(jsonParam.toJSONString()).build();
            EncodeMappingGrpc.EncodeMappingBlockingStub encodeMappingBlockingStub = GrpcClientInitConfig.grpcEncode();
            if(encodeMappingBlockingStub != null) {
                resultBean = encodeMappingBlockingStub.query(request);
                String str = resultBean != null ? resultBean.getData() : null;
                if (StringUtils.hasText(str)) {
                    result = str;
                }
            }
        } catch (Exception e) {
            log.warn("type:{} Value:{}", type, param);
            String errorMsg = String.format("获取解密数据失败 type: %s, result: %s", type, resultBean != null ? resultBean.toString() : "null");
            if (alarmClient != null) {
                alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "加解密GRPC异常", AlarmSendCodeEnum.THIRD_PARTY_API_ERROR.getCode());
            }
        }
        return result;
    }
}

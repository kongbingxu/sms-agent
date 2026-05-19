package com.br.sms.agentcommon.rpcclient;

import com.br.grpc.encodemapping.EncodeMappingGrpc;
import com.br.grpc.utils.BrGrpcUtils;
import com.br.sms.agentcommon.client.AlarmApiClient;
import com.br.sms.agentcommon.common.enums.AlarmSendCodeEnum;
import io.grpc.ManagedChannel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.util.Objects;

/**
 * gRPC 客户端初始化配置：加解密服务通道与 Stub。
 *
 * @author Generated
 */
@Service
@Slf4j
public class GrpcClientInitConfig {

    private static Environment _environment;
    private static AlarmApiClient alarmClient;

    @Autowired
    Environment environment;

    @Autowired
    private AlarmApiClient alarmClientInstance;

    private static final String DOMAIN_SERVICE_NAME = "grpc.brapp.com";


    private static final String ENCODE_SERVICE_NAME = "grpc-encode-mapping-service";



    @PostConstruct
    void init() throws Exception {
        _environment = environment;
        alarmClient = alarmClientInstance;
        if (isDomain()) {
            domainInit();
        } else {
            BrGrpcUtils.initChannels(ENCODE_SERVICE_NAME);
        }
    }

    void domainInit() throws Exception {
        ManagedChannel[] managedChannels = BrGrpcUtils.initChannels(DOMAIN_SERVICE_NAME);
        for (int i = 0; i < managedChannels.length; i++) {

            //加解密
            EncodeMappingGrpc.EncodeMappingBlockingStub _encodeBlockingStub = (EncodeMappingGrpc.EncodeMappingBlockingStub)
                    BrGrpcUtils.newBlockStub(DOMAIN_SERVICE_NAME, managedChannels[i], EncodeMappingGrpc.class);
//            _encodeBlockingStub = _encodeBlockingStub.withDeadlineAfter(10, TimeUnit.SECONDS);
            _encodeBlockingStub.ping(com.br.grpc.encodemapping.PingRequest.newBuilder().build());


        }
    }





    public static EncodeMappingGrpc.EncodeMappingBlockingStub grpcEncode() {
        EncodeMappingGrpc.EncodeMappingBlockingStub _encodeBlockingStub = null;
        try {
            _encodeBlockingStub = (EncodeMappingGrpc.EncodeMappingBlockingStub)
                    BrGrpcUtils.newBlockStub(isDomain() ? DOMAIN_SERVICE_NAME : ENCODE_SERVICE_NAME, EncodeMappingGrpc.class);
        } catch (Exception e) {
            String errorMsg = "加解密grpc客户端错误";
            if (alarmClient != null) {
                alarmClient.sendAlarm(errorMsg + " " + e.getMessage(), "加解密GRPC异常", AlarmSendCodeEnum.THIRD_PARTY_API_ERROR.getCode());
            }
        }
        return _encodeBlockingStub;
    }




    static Boolean isDomain() {
        String grpcInitFlag = _environment.getProperty("grpc.init");
        return Objects.equals(grpcInitFlag, "true");
    }

}

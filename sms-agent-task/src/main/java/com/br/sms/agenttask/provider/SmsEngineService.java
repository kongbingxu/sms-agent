package com.br.sms.agenttask.provider;

import com.br.sms.agenttask.provider.dto.EngineTemplateItem;
import com.br.sms.agenttask.provider.dto.SmsSendRequest;
import com.br.sms.agenttask.provider.dto.SmsSendResponse;

import java.util.List;

/**
 * 短信引擎服务接口：2.2 发送短信、2.1 获取模板列表
 */
public interface SmsEngineService {

    /**
     * 发送短信
     */
    SmsSendResponse sendSms(SmsSendRequest request);

    /**
     * 按商户获取短信模板列表（2.1 接口）
     *
     * @param apiCode 商户 apicode
     * @return 模板列表，失败或空返回空列表
     */
    List<EngineTemplateItem> fetchTemplateList(String apiCode);
}

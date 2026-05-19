package com.br.sms.agentcommon.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.br.sms.agentcommon.entity.SmsAgentDefaultConfig;
import com.br.sms.agentcommon.llm.LlmGenerateResponse;
import com.br.sms.agentcommon.mapper.SmsAgentDefaultConfigMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.concurrent.TimeUnit;

/**
 * sms_agent_default_config 按 key 读取（含 Caffeine 本地缓存、QA 挡板解析）。
 * <p>缓存：按 key，{@value #CACHE_EXPIRE_AFTER_ACCESS_MINUTES} 分钟无访问过期。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SmsAgentDefaultConfigReader {

    public static final String KEY_AI_REPLY_SWITCH = "AI_REPLY_SWITCH";
    public static final String KEY_AI_REPLY_GAP = "AI_REPLY_GAP";

    public static final String KEY_MOCK_LLM_RETURN = "MOCK_LLM_RETURN";
    public static final String KEY_MOCK_SMS_RETURN = "MOCK_SMS_RETURN";

    private static final long DEFAULT_AI_REPLY_GAP_SECONDS = 120L;
    private static final int CACHE_EXPIRE_AFTER_ACCESS_MINUTES = 1;

    private final SmsAgentDefaultConfigMapper defaultConfigMapper;

    private Cache<String, String> defaultConfigCache;

    @PostConstruct
    public void initDefaultConfigCache() {
        defaultConfigCache = Caffeine.newBuilder()
                .maximumSize(1000)
                .expireAfterAccess(CACHE_EXPIRE_AFTER_ACCESS_MINUTES, TimeUnit.MINUTES)
                .build();
    }

    /**
     * 按 key 查询 value，不存在或已逻辑删除返回 null。走 Caffeine，按 key 独立过期。
     */
    public String getValueByKey(String key) {
        if (!StringUtils.hasText(key)) {
            return null;
        }
        return defaultConfigCache.get(key.trim(), this::loadDefaultConfigFromDb);
    }

    /**
     * 批量更新默认配置后失效指定 key 的缓存。
     */
    public void invalidateDefaultConfigKeys(Collection<String> keys) {
        if (keys != null && !keys.isEmpty()) {
            defaultConfigCache.invalidateAll(keys);
            log.warn("默认配置缓存已刷新，失效 keys: {}", keys);
        }
    }

    public void invalidateAllDefaultConfig() {
        defaultConfigCache.invalidateAll();
        log.warn("默认配置缓存已全部清空");
    }

    /**
     * 是否投递用户回复延时 MQ（AI_REPLY_SWITCH）。未配置或解析失败时默认 true。
     */
    public boolean isAiReplyMqEnabled() {
        String raw = getValueByKey(KEY_AI_REPLY_SWITCH);
        if (!StringUtils.hasText(raw)) {
            log.warn("默认配置缺少 key={}，按 true 处理（发送延时 MQ）", KEY_AI_REPLY_SWITCH);
            return true;
        }
        String v = raw.trim().toLowerCase();
        if ("false".equals(v) || "0".equals(v) || "no".equals(v) || "off".equals(v)) {
            return false;
        }
        if ("true".equals(v) || "1".equals(v) || "yes".equals(v) || "on".equals(v)) {
            return true;
        }
        log.warn("默认配置 key={} value={} 无法解析为布尔，按 true 处理", KEY_AI_REPLY_SWITCH, raw);
        return true;
    }

    public long getAiReplyGapSeconds() {
        String raw = getValueByKey(KEY_AI_REPLY_GAP);
        if (!StringUtils.hasText(raw)) {
            log.warn("默认配置缺少 key={}，延时秒数使用默认值 {}", KEY_AI_REPLY_GAP, DEFAULT_AI_REPLY_GAP_SECONDS);
            return DEFAULT_AI_REPLY_GAP_SECONDS;
        }
        try {
            long sec = Long.parseLong(raw.trim());
            if (sec <= 0) {
                log.warn("默认配置 key={} value={} 非正数，延时秒数使用默认值 {}", KEY_AI_REPLY_GAP, raw, DEFAULT_AI_REPLY_GAP_SECONDS);
                return DEFAULT_AI_REPLY_GAP_SECONDS;
            }
            return sec;
        } catch (NumberFormatException e) {
            log.warn("默认配置 key={} value={} 非数字，延时秒数使用默认值 {}", KEY_AI_REPLY_GAP, raw, DEFAULT_AI_REPLY_GAP_SECONDS);
            return DEFAULT_AI_REPLY_GAP_SECONDS;
        }
    }

    /**
     * MOCK_LLM_RETURN：仅 {@code switch==true} 走挡板；{@code false}/缺省/无配置返回 null 走真实接口。
     * {@code switch==true} 时外层 JSON、return 解析失败或 return 为空抛 {@link IllegalStateException}。
     */
    public LlmGenerateResponse llmMockResponseOrNull() {
        String body = mockReturnWhenSwitchTrueOrNull(KEY_MOCK_LLM_RETURN);
        if (body == null) {
            return null;
        }
        try {
            LlmGenerateResponse resp = JSON.parseObject(body, LlmGenerateResponse.class);
            if (resp == null) {
                throw new IllegalStateException(KEY_MOCK_LLM_RETURN + " return 解析结果为 null");
            }
            return resp;
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            log.error("{} return 解析失败", KEY_MOCK_LLM_RETURN, e);
            throw new IllegalStateException(KEY_MOCK_LLM_RETURN + " return 解析失败", e);
        }
    }

    /**
     * MOCK_SMS_RETURN：仅 {@code switch==true} 走挡板；{@code false}/缺省/无配置返回 null 走真实接口。
     * {@code switch==true} 时解析失败或 return 为空抛 {@link IllegalStateException}。
     */
    public JSONObject smsEngineMockPayloadOrNull() {
        String body = mockReturnWhenSwitchTrueOrNull(KEY_MOCK_SMS_RETURN);
        if (body == null) {
            return null;
        }
        try {
            JSONObject obj = JSON.parseObject(body);
            if (obj == null) {
                throw new IllegalStateException(KEY_MOCK_SMS_RETURN + " return 解析结果为 null");
            }
            return obj;
        } catch (IllegalStateException e) {
            throw e;
        } catch (Exception e) {
            log.error("{} return 解析失败", KEY_MOCK_SMS_RETURN, e);
            throw new IllegalStateException(KEY_MOCK_SMS_RETURN + " return 解析失败", e);
        }
    }

    /**
     * @return null 走真实接口；非空为 switch=true 时 return 字段原文（已校验非空）
     */
    private String mockReturnWhenSwitchTrueOrNull(String configKey) {
        String raw = getValueByKey(configKey);
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        JSONObject v;
        try {
            v = JSON.parseObject(raw.trim());
        } catch (Exception e) {
            log.error("{} 配置 JSON 解析失败", configKey, e);
            throw new IllegalStateException(configKey + " 配置 JSON 解析失败", e);
        }
        if (v == null) {
            throw new IllegalStateException(configKey + " 配置解析为空对象");
        }
        if (!Boolean.TRUE.equals(v.getBoolean("switch"))) {
            return null;
        }
        String ret = v.getString("return");
        if (!StringUtils.hasText(ret)) {
            log.error("{} switch=true 但 return 为空", configKey);
            throw new IllegalStateException(configKey + " switch=true 时 return 不能为空");
        }
        return ret;
    }

    private String loadDefaultConfigFromDb(String key) {
        SmsAgentDefaultConfig row = defaultConfigMapper.selectOne(
                new LambdaQueryWrapper<SmsAgentDefaultConfig>()
                        .eq(SmsAgentDefaultConfig::getKey, key)
                        .last("LIMIT 1"));
        return row != null ? row.getValue() : null;
    }
}

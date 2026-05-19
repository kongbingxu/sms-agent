package com.br.sms.agentweb.util;

import com.brgroup.redis.BrRedisClients;
import com.brgroup.redis.client.BrRedisClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Redis 认证/缓存服务（基于 sms_agent_redis 客户端）
 *
 * @author Generated
 */
@Service
@Slf4j
public class RedisAuthService {

    private static final String REDIS_CLIENT_NAME = "sms_agent_redis";

    public void set(String key, String value, String typeNo) {
        try {
            BrRedisClient<String, Object> marketingRedisClient = BrRedisClients.getRedisClient(REDIS_CLIENT_NAME);
            marketingRedisClient.set(getUnionKey(key, typeNo), value);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 写入一个 key 并且添加过期时间
     *
     * @param key    键
     * @param value  值
     * @param period 过期时间（秒）
     * @param typeNo 类型编号（参与联合键）
     */
    public void set(String key, String value, Integer period, String typeNo) {
        try {
            BrRedisClient<String, Object> marketingRedisClient = BrRedisClients.getRedisClient(REDIS_CLIENT_NAME);
            marketingRedisClient.setex(getUnionKey(key, typeNo), period, value);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public String get(String key, String typeNo) {
        try {
            BrRedisClient<String, String> marketingRedisClient = BrRedisClients.getRedisClient(REDIS_CLIENT_NAME);
            return marketingRedisClient.get(getUnionKey(key, typeNo));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 删除 key
     */
    public long del(String key) {
        try {
            BrRedisClient<String, String> marketingRedisClient = BrRedisClients.getRedisClient(REDIS_CLIENT_NAME);
            return marketingRedisClient.del(key);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 删除 key（联合键）
     */
    public long del(String key, String typeNo) {
        try {
            BrRedisClient<String, String> marketingRedisClient = BrRedisClients.getRedisClient(REDIS_CLIENT_NAME);
            return marketingRedisClient.del(getUnionKey(key, typeNo));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * 生成联合主键：typeNo_key（typeNo 为空或空白时仅返回 key）
     */
    public String getUnionKey(String key, String typeNo) {
        StringBuilder strBud = new StringBuilder();
        if (typeNo != null && !typeNo.trim().isEmpty()) {
            strBud.append(typeNo).append("_");
        }
        strBud.append(key);
        return strBud.toString();
    }

    public boolean exists(String key, String typeNo) {
        try {
            BrRedisClient<String, String> marketingRedisClient = BrRedisClients.getRedisClient(REDIS_CLIENT_NAME);
            Long flag = marketingRedisClient.exists(getUnionKey(key, typeNo));
            return flag != null && flag != 0L;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public Boolean expire(String key, String typeNo, int seconds) {
        try {
            BrRedisClient<String, String> marketingRedisClient = BrRedisClients.getRedisClient(REDIS_CLIENT_NAME);
            return marketingRedisClient.expire(getUnionKey(key, typeNo), seconds);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

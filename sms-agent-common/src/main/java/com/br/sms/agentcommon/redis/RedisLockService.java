package com.br.sms.agentcommon.redis;

import com.brgroup.redis.BrRedisClients;
import com.brgroup.redis.client.BrRedisClient;
import io.lettuce.core.ScriptOutputType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 基于集团 {@code br-redis-client-jdk17} 的 Redis 分布式锁（与营销侧 {@code RedisChgService#lock/unlock} 同款 Lua 语义）。
 * <p>使用与 sms-agent-web 中 Redis 认证服务相同的 Redis 客户端名 {@value #REDIS_CLIENT_NAME}。</p>
 */
@Service
@Slf4j
public class RedisLockService {

    /** 与 application 中 br-redis 配置的客户端名一致 */
    public static final String REDIS_CLIENT_NAME = "sms_agent_redis";

    private static final String LOCK_SUCCESS = "OK";
    private static final Long RELEASE_SUCCESS = 1L;

    private static final String LOCK_SCRIPT =
            "return redis.call('set',KEYS[1],ARGV[1],'NX','PX',ARGV[2])";

    private static final String UNLOCK_SCRIPT =
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";

    private static final long DEFAULT_LOCK_WAIT_MS = 30_000L;
    private static final long RETRY_SLEEP_MS = 500L;

    /**
     * 尝试加锁（SET key value NX PX milliseconds）。
     *
     * @param lockKey       锁 key
     * @param requestId     持有者标识（解锁时必须一致，建议 UUID）
     * @param leaseMillis   锁租约毫秒，到期自动释放
     * @return 是否获得锁
     */
    public boolean tryLock(String lockKey, String requestId, long leaseMillis) {
        Objects.requireNonNull(lockKey, "lockKey");
        Objects.requireNonNull(requestId, "requestId");
        try {
            BrRedisClient<String, String> client = BrRedisClients.getRedisClient(REDIS_CLIENT_NAME);
            String[] keys = {lockKey};
            String result = client.eval(LOCK_SCRIPT, ScriptOutputType.STATUS, keys, requestId, Long.toString(leaseMillis));
            return LOCK_SUCCESS.equals(result);
        } catch (Exception e) {
            log.warn("Redis 分布式锁 tryLock 异常, lockKey={}", lockKey, e);
            throw new RuntimeException(e);
        }
    }

    /**
     * 释放锁（仅当 value 与 requestId 一致时删除 key）。
     */
    public boolean unlock(String lockKey, String requestId) {
        Objects.requireNonNull(lockKey, "lockKey");
        Objects.requireNonNull(requestId, "requestId");
        try {
            BrRedisClient<String, String> client = BrRedisClients.getRedisClient(REDIS_CLIENT_NAME);
            String[] keys = {lockKey};
            Long result = client.eval(UNLOCK_SCRIPT, ScriptOutputType.INTEGER, keys, requestId);
            return RELEASE_SUCCESS.equals(result);
        } catch (Exception e) {
            log.warn("Redis 分布式锁 unlock 异常, lockKey={}", lockKey, e);
            throw new RuntimeException(e);
        }
    }

    /**
     * 在超时时间内自旋尝试加锁；超时或等待被中断返回 false，不抛异常（便于业务侧 defer）。
     *
     * @param lockKey      锁 key
     * @param requestId    持有者标识
     * @param leaseMillis  单次持锁租约毫秒
     * @param waitMillis   最长等待毫秒，null 时默认 {@value #DEFAULT_LOCK_WAIT_MS}
     * @return 是否在本窗口内获得锁
     */
    public boolean tryLockWithWait(String lockKey, String requestId, long leaseMillis, Long waitMillis) {
        long deadline = System.currentTimeMillis() + (waitMillis != null ? waitMillis : DEFAULT_LOCK_WAIT_MS);
        while (System.currentTimeMillis() < deadline) {
            if (tryLock(lockKey, requestId, leaseMillis)) {
                return true;
            }
            try {
                Thread.sleep(RETRY_SLEEP_MS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("Redis 分布式锁等待被中断, lockKey={}", lockKey);
                return false;
            }
        }
        log.warn("Redis 分布式锁等待超时未获取, lockKey={}", lockKey);
        return false;
    }

    /**
     * 在超时时间内自旋尝试加锁（与营销侧 {@code RedisChgService#lock} 行为一致，失败抛异常而非返回 false）。
     *
     * @param lockKey      锁 key
     * @param requestId    持有者标识
     * @param leaseMillis  单次持锁租约毫秒
     * @param waitMillis   最长等待毫秒，null 时默认 {@value #DEFAULT_LOCK_WAIT_MS}
     */
    public void lockWithWait(String lockKey, String requestId, long leaseMillis, Long waitMillis) {
        if (!tryLockWithWait(lockKey, requestId, leaseMillis, waitMillis)) {
            throw new IllegalStateException("获取 Redis 锁失败: " + lockKey);
        }
    }
}

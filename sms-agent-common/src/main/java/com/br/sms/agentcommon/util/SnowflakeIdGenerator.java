package com.br.sms.agentcommon.util;

import java.util.concurrent.atomic.AtomicLong;

/**
 * 雪花算法生成全局唯一 ID（64 位 long，可转字符串作为 requestId / MQ 幂等键）。
 * 结构：1 位符号(0) + 41 位时间戳(ms) + 10 位 workerId + 12 位序列号。
 */
public final class SnowflakeIdGenerator {

    private static final long EPOCH = 1609459200000L; // 2021-01-01 00:00:00 UTC
    private static final long WORKER_ID_BITS = 10L;
    private static final long SEQUENCE_BITS = 12L;
    private static final long MAX_WORKER_ID = ~(-1L << WORKER_ID_BITS);
    private static final long MAX_SEQUENCE = ~(-1L << SEQUENCE_BITS);
    private static final long WORKER_ID_SHIFT = SEQUENCE_BITS;
    private static final long TIMESTAMP_SHIFT = SEQUENCE_BITS + WORKER_ID_BITS;

    private final long workerId;
    private final AtomicLong sequence = new AtomicLong(0L);
    private volatile long lastTimestamp = -1L;

    private static final SnowflakeIdGenerator INSTANCE = new SnowflakeIdGenerator(0L);

    public SnowflakeIdGenerator(long workerId) {
        if (workerId < 0 || workerId > MAX_WORKER_ID) {
            throw new IllegalArgumentException("workerId 范围 [0, " + MAX_WORKER_ID + "]");
        }
        this.workerId = workerId;
    }

    /**
     * 获取默认单例（workerId=0），适用于单实例或未配置 worker 场景。
     */
    public static SnowflakeIdGenerator getInstance() {
        return INSTANCE;
    }

    /**
     * 生成下一个 ID（数字，可转 String 作为 requestId）。线程安全。
     */
    public synchronized long nextId() {
        long timestamp = System.currentTimeMillis();
        if (timestamp < lastTimestamp) {
            timestamp = lastTimestamp;
        }
        if (timestamp == lastTimestamp) {
            long seq = sequence.incrementAndGet();
            if (seq > MAX_SEQUENCE) {
                timestamp = tilNextMillis(lastTimestamp);
                sequence.set(0L);
            }
            lastTimestamp = timestamp;
            return ((timestamp - EPOCH) << TIMESTAMP_SHIFT) | (workerId << WORKER_ID_SHIFT) | (seq & MAX_SEQUENCE);
        }
        sequence.set(0L);
        lastTimestamp = timestamp;
        return ((timestamp - EPOCH) << TIMESTAMP_SHIFT) | (workerId << WORKER_ID_SHIFT);
    }

    /**
     * 生成 requestId 字符串（数字字符串，幂等友好）。
     */
    public String nextIdStr() {
        return String.valueOf(nextId());
    }

    private long tilNextMillis(long lastTs) {
        long now = System.currentTimeMillis();
        while (now <= lastTs) {
            now = System.currentTimeMillis();
        }
        return now;
    }
}

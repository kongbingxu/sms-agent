package com.br.sms.agentcommon.util;

import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Agent 编排静默时间窗口：与用户回复 MQ 延时、首次触达跳过共用同一套区间语义（含跨日）。
 * 任一端为空或解析失败则不视为处于静默窗口。
 */
@Slf4j
public final class AgentSilentWindowHelper {

    private static final DateTimeFormatter FMT_FULL = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter FMT_SHORT = DateTimeFormatter.ofPattern("HH:mm");

    private AgentSilentWindowHelper() {
    }

    /**
     * 当前时刻是否落在静默区间内（与 {@link #computeDelaySeconds} 判定一致）。
     */
    public static boolean isNowInSilentWindow(LocalDateTime now, String slientStart, String slientEnd) {
        if (!hasText(slientStart) || !hasText(slientEnd)) {
            return false;
        }
        LocalTime startT = parseTime(slientStart.trim());
        LocalTime endT = parseTime(slientEnd.trim());
        if (startT == null || endT == null) {
            log.warn("静默时间解析失败，slientStart={}, slientEnd={}", slientStart, slientEnd);
            return false;
        }
        return isNowInSilentWindow(now, startT, endT);
    }

    /**
     * 当前时刻是否落在静默区间内（同日 [start,end) 或跨日）。
     */
    public static boolean isNowInSilentWindow(LocalDateTime now, LocalTime startT, LocalTime endT) {
        LocalTime t = now.toLocalTime();
        if (!endT.isBefore(startT)) {
            return !t.isBefore(startT) && t.isBefore(endT);
        }
        return !t.isBefore(startT) || t.isBefore(endT);
    }

    /**
     * 用户回复 MQ 延时：在静默内则延时到静默结束，否则返回基础秒数。
     *
     * @param baseDelaySec 默认间隔（秒）
     * @param slientStart    静默开始
     * @param slientEnd      静默结束（跨日时指次日时刻）
     * @param now            当前时间
     * @return 实际延时秒数（至少为 1）
     */
    public static long computeDelaySeconds(long baseDelaySec, String slientStart, String slientEnd, LocalDateTime now) {
        if (baseDelaySec < 1) {
            baseDelaySec = 1;
        }
        if (!hasText(slientStart) || !hasText(slientEnd)) {
            return baseDelaySec;
        }
        LocalTime startT = parseTime(slientStart.trim());
        LocalTime endT = parseTime(slientEnd.trim());
        if (startT == null || endT == null) {
            log.warn("静默时间解析失败，使用基础延时，slientStart={}, slientEnd={}", slientStart, slientEnd);
            return baseDelaySec;
        }
        if (!isNowInSilentWindow(now, startT, endT)) {
            return baseDelaySec;
        }
        LocalDate today = now.toLocalDate();
        LocalTime t = now.toLocalTime();
        if (!endT.isBefore(startT)) {
            LocalDateTime endAt = LocalDateTime.of(today, endT);
            return clampPositiveSeconds(Duration.between(now, endAt).getSeconds());
        }
        if (!t.isBefore(startT)) {
            LocalDateTime endAt = LocalDateTime.of(today.plusDays(1), endT);
            return clampPositiveSeconds(Duration.between(now, endAt).getSeconds());
        }
        if (t.isBefore(endT)) {
            LocalDateTime endAt = LocalDateTime.of(today, endT);
            return clampPositiveSeconds(Duration.between(now, endAt).getSeconds());
        }
        return baseDelaySec;
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static long clampPositiveSeconds(long sec) {
        if (sec <= 0) {
            return 1;
        }
        return sec;
    }

    private static LocalTime parseTime(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            if (s.length() <= 5) {
                return LocalTime.parse(s, FMT_SHORT);
            }
            return LocalTime.parse(s, FMT_FULL);
        } catch (DateTimeParseException e) {
            try {
                return LocalTime.parse(s, FMT_SHORT);
            } catch (DateTimeParseException e2) {
                return null;
            }
        }
    }
}

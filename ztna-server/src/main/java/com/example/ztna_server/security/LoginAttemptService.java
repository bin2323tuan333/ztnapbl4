package com.example.ztna_server.security;

import com.example.ztna_server.exception.AppException;
import com.example.ztna_server.exception.ErrorCode;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Chống dò mật khẩu: đếm số lần đăng nhập sai theo tên đăng nhập và theo IP.
 * Sai quá ngưỡng trong cửa sổ 5 phút thì chặn 5 phút. Lưu trong bộ nhớ, restart server là xoá.
 */
@Component
public class LoginAttemptService {

    static final int MAX_FAILS_PER_USER = 5;
    static final int MAX_FAILS_PER_IP = 20;
    static final Duration WINDOW = Duration.ofMinutes(5);
    static final Duration LOCK_TIME = Duration.ofMinutes(5);

    private record Counter(int fails, Instant windowStart, Instant lockedUntil) {}

    private final Map<String, Counter> counters = new ConcurrentHashMap<>();

    public void checkAllowed(String username, String ip) {
        Instant now = Instant.now();
        if (isLocked(userKey(username), now) || isLocked(ipKey(ip), now)) {
            throw new AppException(ErrorCode.TOO_MANY_LOGIN_ATTEMPTS);
        }
    }

    public void onFailure(String username, String ip) {
        Instant now = Instant.now();
        record(userKey(username), MAX_FAILS_PER_USER, now);
        record(ipKey(ip), MAX_FAILS_PER_IP, now);
    }

    public void onSuccess(String username, String ip) {
        counters.remove(userKey(username));

    }

    private boolean isLocked(String key, Instant now) {
        Counter c = counters.get(key);
        return c != null && c.lockedUntil() != null && c.lockedUntil().isAfter(now);
    }

    private void record(String key, int maxFails, Instant now) {
        counters.compute(key, (k, c) -> {
            if (c == null || c.windowStart().plus(WINDOW).isBefore(now)
                    || (c.lockedUntil() != null && !c.lockedUntil().isAfter(now))) {
                c = new Counter(0, now, null);
            }
            int fails = c.fails() + 1;
            Instant lockedUntil = fails >= maxFails ? now.plus(LOCK_TIME) : null;
            return new Counter(fails, c.windowStart(), lockedUntil);
        });
    }

    private static String userKey(String username) {
        return "u:" + (username == null ? "" : username.trim().toLowerCase(Locale.ROOT));
    }

    private static String ipKey(String ip) {
        return "ip:" + (ip == null ? "unknown" : ip);
    }
}

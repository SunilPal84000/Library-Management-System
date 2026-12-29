package com.library.security;

import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;

@Service
public class LoginAttemptService {

    private static final int MAX_FAILED_ATTEMPTS = 5;
    private static final long LOCK_DURATION_MS = 5 * 60 * 1000L; // 5 minutes

    private static final class AttemptState {
        int failedCount;
        long windowStartMs;
        long lockedUntilMs;
    }

    private final ConcurrentHashMap<String, AttemptState> attempts = new ConcurrentHashMap<>();

    public boolean isLocked(String ip, String identifier) {
        if (identifier == null || identifier.isBlank()) return false;
        String key = buildKey(ip, identifier);
        AttemptState state = attempts.get(key);
        if (state == null) return false;
        long now = System.currentTimeMillis();
        if (state.lockedUntilMs > now) {
            return true;
        }
        if (state.lockedUntilMs > 0 && state.lockedUntilMs <= now) {
            attempts.remove(key);
        }
        return false;
    }

    public long getRemainingLockSeconds(String ip, String identifier) {
        AttemptState state = attempts.get(buildKey(ip, identifier));
        if (state == null) return 0;
        long rem = state.lockedUntilMs - System.currentTimeMillis();
        return rem > 0 ? Math.max(1L, (rem + 999L) / 1000L) : 0L;
    }

    public void recordFailure(String ip, String identifier) {
        if (identifier == null || identifier.isBlank()) return;
        if (attempts.size() > 10000) {
            attempts.clear();
        }
        String key = buildKey(ip, identifier);
        long now = System.currentTimeMillis();
        attempts.compute(key, (k, existing) -> {
            AttemptState state = (existing == null || now - existing.windowStartMs > LOCK_DURATION_MS)
                    ? new AttemptState()
                    : existing;
            if (state.windowStartMs == 0) {
                state.windowStartMs = now;
            }
            state.failedCount++;
            if (state.failedCount >= MAX_FAILED_ATTEMPTS) {
                state.lockedUntilMs = now + LOCK_DURATION_MS;
            }
            return state;
        });
    }

    public void recordSuccess(String ip, String identifier) {
        if (identifier == null || identifier.isBlank()) return;
        attempts.remove(buildKey(ip, identifier));
    }

    private String buildKey(String ip, String identifier) {
        return (ip != null ? ip : "unknown") + "|" + identifier.trim().toLowerCase();
    }
}

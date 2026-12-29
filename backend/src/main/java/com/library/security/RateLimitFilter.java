package com.library.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private record Rule(String bucket, int maxRequests, long windowMs) {}

    private final ConcurrentHashMap<String, Deque<Long>> requestWindows = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        Rule rule = matchRule(request.getRequestURI());
        if (rule == null) {
            filterChain.doFilter(request, response);
            return;
        }

        if (requestWindows.size() > 20000) {
            requestWindows.clear();
        }

        String clientIp = request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
        String key = rule.bucket() + ":" + clientIp;
        long now = System.currentTimeMillis();

        Deque<Long> timestamps = requestWindows.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > rule.windowMs()) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= rule.maxRequests()) {
                long oldest = timestamps.peekFirst() != null ? timestamps.peekFirst() : now;
                long retryAfterSec = Math.max(1L, ((rule.windowMs() - (now - oldest)) + 999L) / 1000L);
                response.setStatus(429);
                response.setHeader("Retry-After", String.valueOf(retryAfterSec));
                response.setContentType("application/json");
                response.getWriter().write(
                        "{\"status\":429,\"error\":\"Too Many Requests\",\"message\":\"Rate limit exceeded. Please retry after "
                                + retryAfterSec + " seconds.\"}"
                );
                return;
            }
            timestamps.addLast(now);
        }

        filterChain.doFilter(request, response);
    }

    private Rule matchRule(String uri) {
        if (uri == null) return null;
        if ("/api/auth/login".equals(uri)) {
            return new Rule("auth-login", 50, 60_000L);
        }
        if ("/api/auth/register".equals(uri)) {
            return new Rule("auth-register", 10, 10 * 60_000L);
        }
        if ("/api/auth/forgot-password".equals(uri)
                || "/api/auth/forgot-password-otp".equals(uri)
                || "/api/auth/reset-password".equals(uri)
                || "/api/auth/reset-password-otp".equals(uri)) {
            return new Rule("auth-reset", 12, 5 * 60_000L);
        }
        return null;
    }
}

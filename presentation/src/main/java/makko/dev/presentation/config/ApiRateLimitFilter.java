package makko.dev.presentation.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Gioi han tan suat don gian theo IP cho /api/** (in-memory, fixed window).
 * Muc tieu: giam spam/DoS co ban. Khong thay the WAF/rate-limit o tang ha tang.
 */
@Component
public class ApiRateLimitFilter extends OncePerRequestFilter {

    private static final class Window {
        volatile long windowStartEpochSec;
        final AtomicInteger count = new AtomicInteger(0);
    }

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final boolean enabled;
    private final int maxRequests;
    private final int windowSeconds;

    public ApiRateLimitFilter(
            @Value("${ppa.security.rate-limit-enabled:true}") boolean enabled,
            @Value("${ppa.security.rate-limit-max-requests:120}") int maxRequests,
            @Value("${ppa.security.rate-limit-window-seconds:60}") int windowSeconds) {
        this.enabled = enabled;
        this.maxRequests = maxRequests;
        this.windowSeconds = windowSeconds;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!enabled) return true;
        String path = request.getRequestURI();
        if (path == null || !path.startsWith("/api/")) return true;
        // Tim kiem Internet la request dai, nguoi dung bam 1 lan; quota provider (GitHub
        // 10/phut) va khoa nut o UI da gioi han. De trong bucket chung thi request nay bi
        // 429 lan tu cac API khac cua trang.
        return path.startsWith("/api/v1/internet-search/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String key = clientKey(request);
        long now = Instant.now().getEpochSecond();
        Window w = windows.computeIfAbsent(key, k -> {
            Window nw = new Window();
            nw.windowStartEpochSec = now;
            return nw;
        });

        int current;
        synchronized (w) {
            if (now - w.windowStartEpochSec >= windowSeconds) {
                w.windowStartEpochSec = now;
                w.count.set(0);
            }
            current = w.count.incrementAndGet();
        }

        // Don dep co ban de map khong phinh vo han.
        if (windows.size() > 10000) {
            windows.entrySet().removeIf(e -> now - e.getValue().windowStartEpochSec > windowSeconds * 2L);
        }

        if (current > maxRequests) {
            response.setStatus(429);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Too many requests. Please retry later.\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }

    private String clientKey(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            return (comma > 0 ? forwarded.substring(0, comma) : forwarded).trim();
        }
        String ip = request.getRemoteAddr();
        return ip == null ? "unknown" : ip;
    }
}

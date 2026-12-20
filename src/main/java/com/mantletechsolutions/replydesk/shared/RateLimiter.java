package com.mantletechsolutions.replydesk.shared;

import jakarta.servlet.http.HttpServletRequest;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Per-IP request limits held in memory (one machine), the same as the Node app's limiter(). */
@Component
public class RateLimiter {
    private static final long MINUTE = 60_000, TEN_MINUTES = 600_000;
    private final int authMax;
    private final ConcurrentHashMap<String, Window> hits = new ConcurrentHashMap<>();

    public RateLimiter(AppProperties props) { this.authMax = props.authLimit() > 0 ? props.authLimit() : 10; }

    private static final class Window {
        int count;
        final long until;
        Window(long until) { this.until = until; }
    }

    /** Questions from customers: 20 a minute. */
    public void ask(HttpServletRequest req) { check("ask", req, 20, MINUTE); }

    /** Enquiries from customers: 6 every 10 minutes. */
    public void enquiry(HttpServletRequest req) { check("enquiry", req, 6, TEN_MINUTES); }

    /** Sign up, log in and password reset: 10 every 10 minutes. */
    public void auth(HttpServletRequest req) { check("auth", req, authMax, TEN_MINUTES); }

    private void check(String bucket, HttpServletRequest req, int max, long ms) {
        long now = System.currentTimeMillis();
        Window w = hits.compute(bucket + ":" + req.getRemoteAddr(), (k, v) -> {
            Window x = v == null || v.until < now ? new Window(now + ms) : v;
            x.count++;
            return x;
        });
        if (w.count > max) throw new ApiException(429, "Too many requests. Please try again shortly.");
    }

    /** Clears every count. Tests start each case with fresh limits, as each Node test had a fresh app. */
    public void forgetAll() { hits.clear(); }

    @Scheduled(fixedDelay = MINUTE)
    void forgetOld() {
        long now = System.currentTimeMillis();
        hits.values().removeIf(w -> w.until < now);
    }
}

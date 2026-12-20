package com.mantletechsolutions.replydesk.shared;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.regex.Pattern;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;

/** Security headers on every answer, and the JSON-only rule that stops other websites acting with an owner's cookie. */
@Configuration
public class WebFilters {
    public static final String CSP = "default-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; base-uri 'none'; form-action 'self'";
    private static final Pattern JSON = Pattern.compile("^application/json\\b", Pattern.CASE_INSENSITIVE);
    private static final long MAX_BODY = 8L * 1024 * 1024;

    @Bean
    FilterRegistrationBean<OncePerRequestFilter> securityHeaders() {
        var f = new FilterRegistrationBean<OncePerRequestFilter>(new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws ServletException, IOException {
                String path = req.getRequestURI();
                if (!path.equals("/stripe/webhook")) {
                    res.setHeader("X-Content-Type-Options", "nosniff");
                    res.setHeader("Referrer-Policy", "same-origin");
                    if (!path.startsWith("/chat/")) res.setHeader("X-Frame-Options", "DENY");
                    res.setHeader("Content-Security-Policy", CSP);
                }
                chain.doFilter(req, res);
            }
        });
        f.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return f;
    }

    @Bean
    FilterRegistrationBean<OncePerRequestFilter> jsonOnly() {
        var f = new FilterRegistrationBean<OncePerRequestFilter>(new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain) throws ServletException, IOException {
                String path = req.getRequestURI();
                if (path.startsWith("/api/") && !path.startsWith("/api/public/") && !req.getMethod().equals("GET")
                        && !JSON.matcher(req.getContentType() == null ? "" : req.getContentType()).find()) {
                    write(res, 415, "JSON only");
                    return;
                }
                if (req.getContentLengthLong() > MAX_BODY) {
                    write(res, 413, "That file is too big");
                    return;
                }
                chain.doFilter(req, res);
            }
        });
        f.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
        return f;
    }

    static void write(HttpServletResponse res, int status, String message) throws IOException {
        res.setStatus(status);
        res.setContentType("application/json");
        res.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}

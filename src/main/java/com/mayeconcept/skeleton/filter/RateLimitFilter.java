package com.mayeconcept.skeleton.filter;

import com.mayeconcept.skeleton.config.SecurityConfig;
import com.mayeconcept.skeleton.infrastructure.ratelimit.Limits;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

@Component
@Order(-150)
public class RateLimitFilter extends OncePerRequestFilter {
    private final Limits limits;
    private final ObjectMapper mapper;

    public RateLimitFilter(Limits limits, ObjectMapper mapper) {
        this.limits = limits;
        this.mapper = mapper;
    }

    protected void doFilterInternal(
            HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        String path = req.getRequestURI();
        if (path.startsWith("/api/") && !req.getMethod().equals("OPTIONS")) {
            String key = "ip:" + req.getRemoteAddr();
            long delay = limits.waitSeconds(key, "api");
            if (delay == 0
                    && path.matches(
                            "/api/v1/auth/(login|register|resend-verification|forgot-password)"))
                delay = limits.waitSeconds(key, path.substring(path.lastIndexOf('/') + 1));
            if (delay > 0) {
                res.setHeader("Retry-After", Long.toString(delay));
                SecurityConfig.error(res, HttpStatus.TOO_MANY_REQUESTS, mapper);
                return;
            }
        }
        chain.doFilter(req, res);
    }
}

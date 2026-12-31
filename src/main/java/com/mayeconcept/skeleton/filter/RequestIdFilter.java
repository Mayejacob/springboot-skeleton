package com.mayeconcept.skeleton.filter;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.*;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

@Component
@Order(-200)
public class RequestIdFilter extends OncePerRequestFilter {
    protected void doFilterInternal(
            HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        String id = req.getHeader("X-Request-ID");
        if (id == null || !id.matches("[a-zA-Z0-9_.-]{1,64}")) id = UUID.randomUUID().toString();
        res.setHeader("X-Request-ID", id);
        long start = System.nanoTime();
        try (var ignored = MDC.putCloseable("requestId", id)) {
            try {
                chain.doFilter(req, res);
            } finally {
                LoggerFactory.getLogger(getClass())
                        .info(
                                "{} {} {} {}ms",
                                req.getMethod(),
                                req.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE),
                                res.getStatus(),
                                (System.nanoTime() - start) / 1000000);
            }
        }
    }
}

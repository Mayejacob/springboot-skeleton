package com.mayeconcept.skeleton.controller;

import com.mayeconcept.skeleton.common.exception.GlobalExceptionHandler;
import com.mayeconcept.skeleton.dto.Contracts.*;
import com.mayeconcept.skeleton.infrastructure.ratelimit.Limits;
import java.lang.reflect.Type;
import java.util.*;
import org.springframework.core.MethodParameter;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

@org.springframework.core.annotation.Order(1)
@RestControllerAdvice(assignableTypes = AuthController.class)
public class AccountLimitAdvice extends RequestBodyAdviceAdapter {
    private final Limits limits;

    public AccountLimitAdvice(Limits limits) {
        this.limits = limits;
    }

    public boolean supports(MethodParameter p, Type t, Class<? extends HttpMessageConverter<?>> c) {
        return true;
    }

    public Object afterBodyRead(
            Object body,
            HttpInputMessage in,
            MethodParameter p,
            Type type,
            Class<? extends HttpMessageConverter<?>> c) {
        String email =
                switch (body) {
                    case Register r -> r.email();
                    case Login l -> l.email();
                    case EmailRequest e -> e.email();
                    default -> null;
                };
        if (email != null) {
            var request =
                    ((org.springframework.web.context.request.ServletRequestAttributes)
                                    org.springframework.web.context.request.RequestContextHolder
                                            .currentRequestAttributes())
                            .getRequest();
            String path = request.getRequestURI();
            String hash =
                    java.util
                            .UUID
                            .nameUUIDFromBytes(
                                    email.strip()
                                            .toLowerCase(Locale.ROOT)
                                            .getBytes(java.nio.charset.StandardCharsets.UTF_8))
                            .toString();
            long wait =
                    limits.waitSeconds(
                            "account:" + hash, path.substring(path.lastIndexOf('/') + 1));
            if (wait > 0) throw new Limited(wait);
        }
        return body;
    }

    static class Limited extends RuntimeException {
        final long delay;

        Limited(long delay) {
            this.delay = delay;
        }
    }

    @ExceptionHandler(Limited.class)
    ResponseEntity<ProblemDetail> limited(Limited ex) {
        return ResponseEntity.status(429)
                .header("Retry-After", Long.toString(ex.delay))
                .body(
                        GlobalExceptionHandler.detail(
                                HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_REQUESTS"));
    }
}

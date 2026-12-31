package com.mayeconcept.skeleton.common.exception;

import java.util.*;
import org.slf4j.*;
import org.springframework.dao.*;
import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
public class GlobalExceptionHandler {
    public static ProblemDetail detail(HttpStatus status, String code) {
        var d = ProblemDetail.forStatusAndDetail(status, status.getReasonPhrase());
        d.setProperty("code", code);
        d.setProperty("requestId", MDC.get("requestId"));
        return d;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handle(Exception e) {
        if (e instanceof Problem p) return detail(p.status, p.getMessage());
        if (e instanceof MethodArgumentNotValidException v) {
            var d = detail(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED");
            var fields = new TreeMap<String, String>();
            v.getBindingResult()
                    .getFieldErrors()
                    .forEach(f -> fields.putIfAbsent(f.getField(), f.getDefaultMessage()));
            d.setProperty("errors", fields);
            return d;
        }
        if (e instanceof AccessDeniedException) return detail(HttpStatus.FORBIDDEN, "FORBIDDEN");
        if (e instanceof DataIntegrityViolationException
                || e instanceof OptimisticLockingFailureException)
            return detail(HttpStatus.CONFLICT, "CONFLICT");
        if (e instanceof ErrorResponse r && r.getStatusCode().is4xxClientError()) {
            var s = HttpStatus.valueOf(r.getStatusCode().value());
            return detail(s, s.name());
        }
        if (e instanceof org.springframework.beans.TypeMismatchException
                || e instanceof org.springframework.http.converter.HttpMessageNotReadableException)
            return detail(HttpStatus.BAD_REQUEST, "INVALID_REQUEST");
        LoggerFactory.getLogger(getClass()).error("Request failed: {}", e.getClass().getName());
        return detail(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR");
    }
}

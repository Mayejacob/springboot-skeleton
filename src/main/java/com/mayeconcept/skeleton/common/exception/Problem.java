package com.mayeconcept.skeleton.common.exception;

import org.springframework.http.HttpStatus;

public class Problem extends RuntimeException {
    public final HttpStatus status;

    public Problem(HttpStatus status, String code) {
        super(code);
        this.status = status;
    }

    public static Problem invalid() {
        return new Problem(HttpStatus.BAD_REQUEST, "INVALID_REQUEST");
    }

    public static Problem unauthorized() {
        return new Problem(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS");
    }

    public static Problem denied() {
        return new Problem(HttpStatus.FORBIDDEN, "FORBIDDEN");
    }

    public static Problem missing() {
        return new Problem(HttpStatus.NOT_FOUND, "NOT_FOUND");
    }

    public static Problem conflict() {
        return new Problem(HttpStatus.CONFLICT, "CONFLICT");
    }
}

package com.mayeconcept.skeleton.config;

import jakarta.validation.constraints.*;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("app.auth")
public record AuthSettings(
        @NotBlank String issuer,
        @NotBlank String audience,
        @Min(1) @Max(1440) int minutes,
        @Min(1) @Max(365) int days,
        boolean registration,
        boolean verification,
        @NotBlank String frontend,
        String privateKey,
        String publicKey) {}

package com.mayeconcept.skeleton.dto;

import com.mayeconcept.skeleton.entity.User.Status;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;

public final class Contracts {
    private Contracts() {}

    public record Register(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(min = 12, max = 72) String password,
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName) {}

    public record Login(
            @NotBlank @Email @Size(max = 320) String email,
            @NotBlank @Size(max = 72) String password) {}

    public record EmailRequest(@NotBlank @Email @Size(max = 320) String email) {}

    public record Refresh(@NotBlank @Size(max = 128) String refreshToken) {}

    public record Verify(@NotBlank @Size(max = 128) String token) {}

    public record Reset(
            @NotBlank @Size(max = 128) String token,
            @NotBlank @Size(min = 12, max = 72) String password) {}

    public record Change(
            @NotBlank @Size(max = 72) String currentPassword,
            @NotBlank @Size(min = 12, max = 72) String password) {}

    public record Profile(
            @Pattern(regexp = "(?s).*\\S.*") @Size(max = 100) String firstName,
            @Pattern(regexp = "(?s).*\\S.*") @Size(max = 100) String lastName) {}

    public record SetStatus(@NotNull Status status) {}

    public record Grants(@NotEmpty Set<@NotNull UUID> roleIds) {}

    public record RoleInput(
            @NotNull @Pattern(regexp = "[A-Z][A-Z0-9_]{1,63}") String name,
            @NotNull Set<@NotBlank String> permissions) {}

    public record RoleResponse(UUID id, String name, Set<String> permissions) {}

    public record UserResponse(
            UUID id,
            String email,
            String firstName,
            String lastName,
            Status status,
            Instant createdAt,
            Set<String> roles) {}

    public record Tokens(String accessToken, String refreshToken, long expiresIn) {}
}

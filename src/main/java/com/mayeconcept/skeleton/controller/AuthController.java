package com.mayeconcept.skeleton.controller;

import com.mayeconcept.skeleton.common.response.*;
import com.mayeconcept.skeleton.dto.Contracts.*;
import com.mayeconcept.skeleton.service.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService auth;
    private final TokenService tokens;

    public AuthController(AuthService auth, TokenService tokens) {
        this.auth = auth;
        this.tokens = tokens;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserResponse> register(@RequestBody @Valid Register body) {
        return ApiResponse.ok(auth.register(body));
    }

    @PostMapping("/login")
    public ApiResponse<Tokens> login(@RequestBody @Valid Login body) {
        return ApiResponse.ok(auth.login(body));
    }

    @PostMapping("/refresh")
    public ApiResponse<Tokens> refresh(@RequestBody @Valid Refresh body) {
        return ApiResponse.ok(tokens.refresh(body.refreshToken()));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody @Valid Refresh body) {
        tokens.logout(body.refreshToken());
    }

    @PostMapping("/logout-all")
    @SecurityRequirement(name = "bearer")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutAll(Principal p) {
        tokens.logoutAll(UUID.fromString(p.getName()));
    }

    @PostMapping("/verify-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verify(@RequestBody @Valid Verify body) {
        auth.verify(body.token());
    }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@RequestBody @Valid Reset body) {
        auth.reset(body);
    }

    @PostMapping({"/resend-verification", "/forgot-password"})
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<Void> request(
            @RequestBody @Valid EmailRequest body, jakarta.servlet.http.HttpServletRequest req) {
        auth.request(body.email(), req.getRequestURI().endsWith("resend-verification"));
        return ApiResponse.message("If eligible, you will receive an email.");
    }
}

package com.mayeconcept.skeleton.controller;

import com.mayeconcept.skeleton.common.response.*;
import com.mayeconcept.skeleton.dto.Contracts.*;
import com.mayeconcept.skeleton.entity.User;
import com.mayeconcept.skeleton.service.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.*;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/users")
@SecurityRequirement(name = "bearer")
public class UserController {
    private final UserService users;
    private final AuthService auth;
    private final RoleService roles;

    public UserController(UserService users, AuthService auth, RoleService roles) {
        this.users = users;
        this.auth = auth;
        this.roles = roles;
    }

    @GetMapping("/me")
    public ApiResponse<UserResponse> me(Principal p) {
        return ApiResponse.ok(users.get(UUID.fromString(p.getName())));
    }

    @PatchMapping("/me")
    public ApiResponse<UserResponse> edit(Principal p, @RequestBody @Valid Profile body) {
        return ApiResponse.ok(users.edit(UUID.fromString(p.getName()), body));
    }

    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void password(Principal p, @RequestBody @Valid Change body) {
        auth.change(UUID.fromString(p.getName()), body);
    }

    @GetMapping
    public ApiResponse<PageData<UserResponse>> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int perPage,
            @RequestParam(defaultValue = "createdAt") String sort,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) User.Status status) {
        return ApiResponse.ok(users.list(page, perPage, sort, direction, search, status));
    }

    @GetMapping("/{id}")
    public ApiResponse<UserResponse> get(@PathVariable UUID id) {
        return ApiResponse.ok(users.get(id));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<UserResponse> status(
            Principal p, @PathVariable UUID id, @Valid @RequestBody SetStatus body) {
        return ApiResponse.ok(users.status(UUID.fromString(p.getName()), id, body.status()));
    }

    @PutMapping("/{id}/roles")
    public ApiResponse<UserResponse> assign(
            Principal p, @PathVariable UUID id, @Valid @RequestBody Grants body) {
        return ApiResponse.ok(roles.assign(UUID.fromString(p.getName()), id, body));
    }
}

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
@RequestMapping("/api/v1/roles")
@SecurityRequirement(name = "bearer")
public class RoleController {
    private final RoleService roles;

    public RoleController(RoleService roles) {
        this.roles = roles;
    }

    @GetMapping
    public ApiResponse<List<RoleResponse>> all() {
        return ApiResponse.ok(roles.all());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<RoleResponse> create(Principal p, @Valid @RequestBody RoleInput body) {
        return ApiResponse.ok(roles.save(UUID.fromString(p.getName()), null, body));
    }

    @PatchMapping("/{id}")
    public ApiResponse<RoleResponse> edit(
            Principal p, @PathVariable UUID id, @Valid @RequestBody RoleInput body) {
        return ApiResponse.ok(roles.save(UUID.fromString(p.getName()), id, body));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(Principal p, @PathVariable UUID id) {
        roles.delete(UUID.fromString(p.getName()), id);
    }
}

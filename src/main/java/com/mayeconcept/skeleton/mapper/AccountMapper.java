package com.mayeconcept.skeleton.mapper;

import com.mayeconcept.skeleton.dto.Contracts.*;
import com.mayeconcept.skeleton.entity.*;
import java.util.stream.Collectors;

public final class AccountMapper {
    private AccountMapper() {}

    public static UserResponse user(User u) {
        return new UserResponse(
                u.getId(),
                u.getEmail(),
                u.getFirstName(),
                u.getLastName(),
                u.getStatus(),
                u.getCreatedAt(),
                u.getRoles().stream().map(Role::getName).collect(Collectors.toSet()));
    }

    public static RoleResponse role(Role r) {
        return new RoleResponse(
                r.getId(),
                r.getName(),
                r.getPermissions().stream().map(Permission::getName).collect(Collectors.toSet()));
    }
}

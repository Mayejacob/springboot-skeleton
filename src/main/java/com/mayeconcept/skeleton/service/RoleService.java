package com.mayeconcept.skeleton.service;

import com.mayeconcept.skeleton.common.exception.Problem;
import com.mayeconcept.skeleton.dto.Contracts.*;
import com.mayeconcept.skeleton.entity.*;
import com.mayeconcept.skeleton.mapper.AccountMapper;
import com.mayeconcept.skeleton.repository.*;
import java.util.*;
import org.springframework.cache.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@PreAuthorize("hasAuthority('roles:manage')")
public class RoleService {
    private final UserRepository users;
    private final AuditLog audit;
    private final RoleRepository roles;
    private final PermissionRepository permissions;
    private final TokenRepository tokens;
    private static final Set<String> FIXED = Set.of("SUPER_ADMIN", "ADMIN", "USER");

    public RoleService(
            UserRepository users,
            AuditLog audit,
            RoleRepository roles,
            PermissionRepository permissions,
            TokenRepository tokens) {
        this.users = users;
        this.audit = audit;
        this.roles = roles;
        this.permissions = permissions;
        this.tokens = tokens;
    }

    @Cacheable(value = "roles", key = "'all'")
    public List<RoleResponse> all() {
        return roles.findAll().stream().map(AccountMapper::role).toList();
    }

    private Role editable(UUID id) {
        var role = roles.findById(id).orElseThrow(Problem::missing);
        if (FIXED.contains(role.getName())) throw Problem.denied();
        return role;
    }

    @CacheEvict(value = "roles", key = "'all'")
    public RoleResponse save(UUID actor, UUID id, RoleInput r) {
        if (FIXED.contains(r.name()) || r.permissions().contains("roles:manage"))
            throw Problem.denied();
        var role = id == null ? new Role(r.name()) : editable(id);
        role.update(
                r.name(),
                r.permissions().stream()
                        .map(p -> permissions.findByName(p).orElseThrow(Problem::invalid))
                        .toList());
        roles.saveAndFlush(role);
        audit.record(actor, "ROLE_SAVED", role.getId());
        return AccountMapper.role(role);
    }

    @CacheEvict(value = "roles", key = "'all'")
    public void delete(UUID actor, UUID id) {
        var role = editable(id);
        if (users.existsByRoles_Id(id)) throw Problem.conflict();
        roles.delete(role);
        audit.record(actor, "ROLE_DELETED", id);
    }

    public UserResponse assign(UUID actor, UUID id, Grants input) {
        var user = users.lock(id).orElseThrow(Problem::missing);
        if (actor.equals(id)
                || user.getRoles().stream().anyMatch(r -> r.getName().equals("SUPER_ADMIN")))
            throw Problem.denied();
        var grants = roles.findAllById(input.roleIds());
        if (grants.size() != input.roleIds().size()) throw Problem.invalid();
        if (grants.stream().anyMatch(r -> r.getName().equals("SUPER_ADMIN")))
            throw Problem.denied();
        user.getRoles().clear();
        user.getRoles().addAll(grants);
        user.invalidate();
        tokens.revokeAll(id);
        audit.record(actor, "ROLES_ASSIGNED", id);
        return AccountMapper.user(user);
    }
}

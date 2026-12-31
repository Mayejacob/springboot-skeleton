package com.mayeconcept.skeleton.service;

import com.mayeconcept.skeleton.common.exception.Problem;
import com.mayeconcept.skeleton.common.response.PageData;
import com.mayeconcept.skeleton.dto.Contracts.*;
import com.mayeconcept.skeleton.entity.*;
import com.mayeconcept.skeleton.mapper.AccountMapper;
import com.mayeconcept.skeleton.repository.*;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class UserService {
    private final UserRepository users;
    private final AuditLog audit;
    private final TokenRepository tokens;

    public UserService(UserRepository users, AuditLog audit, TokenRepository tokens) {
        this.users = users;
        this.audit = audit;
        this.tokens = tokens;
    }

    @PreAuthorize("#id.toString()==authentication.name or hasAuthority('users:read')")
    public UserResponse get(UUID id) {
        return AccountMapper.user(users.findById(id).orElseThrow(Problem::missing));
    }

    @Transactional
    @PreAuthorize("#id.toString()==authentication.name")
    public UserResponse edit(UUID id, Profile r) {
        var u = users.lock(id).orElseThrow(Problem::missing);
        u.profile(r.firstName(), r.lastName());
        audit.record(id, "PROFILE", id);
        return AccountMapper.user(u);
    }

    @PreAuthorize("hasAuthority('users:read')")
    public PageData<UserResponse> list(
            int page,
            int perPage,
            String sort,
            Sort.Direction direction,
            String search,
            User.Status status) {
        if (page < 0
                || page > 100000
                || perPage < 1
                || perPage > 100
                || search.length() > 100
                || !Set.of("email", "createdAt", "firstName", "lastName").contains(sort))
            throw Problem.invalid();
        Specification<User> filter =
                (root, q, b) -> {
                    var term =
                            "%"
                                    + search.toLowerCase(Locale.ROOT)
                                            .replace("!", "!!")
                                            .replace("%", "!%")
                                            .replace("_", "!_")
                                    + "%";
                    var match =
                            b.or(
                                    b.like(root.get("email"), term, '!'),
                                    b.like(b.lower(root.get("firstName")), term, '!'),
                                    b.like(b.lower(root.get("lastName")), term, '!'));
                    return status == null
                            ? match
                            : b.and(match, b.equal(root.get("status"), status));
                };
        return PageData.from(
                users.findAll(filter, PageRequest.of(page, perPage, Sort.by(direction, sort, "id")))
                        .map(AccountMapper::user));
    }

    @Transactional
    @PreAuthorize("hasAuthority('users:update')")
    public UserResponse status(UUID actor, UUID id, User.Status value) {
        var u = users.lock(id).orElseThrow(Problem::missing);
        if (actor.equals(id)
                || u.getStatus() == User.Status.PENDING
                || value == User.Status.PENDING
                || u.getRoles().stream().anyMatch(r -> !r.getName().equals("USER")))
            throw Problem.denied();
        u.status(value);
        tokens.revokeAll(id);
        audit.record(actor, "STATUS_" + value, id);
        return AccountMapper.user(u);
    }
}

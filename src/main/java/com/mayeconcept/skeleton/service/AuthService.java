package com.mayeconcept.skeleton.service;

import com.mayeconcept.skeleton.common.exception.Problem;
import com.mayeconcept.skeleton.config.AuthSettings;
import com.mayeconcept.skeleton.dto.Contracts.*;
import com.mayeconcept.skeleton.entity.User;
import com.mayeconcept.skeleton.event.EmailEvent;
import com.mayeconcept.skeleton.infrastructure.mail.*;
import com.mayeconcept.skeleton.mapper.AccountMapper;
import com.mayeconcept.skeleton.repository.*;
import java.time.*;
import java.util.*;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class AuthService {
    private final AuthSettings settings;
    private final UserRepository users;
    private final RoleRepository roles;
    private final TokenRepository store;
    private final TokenService tokens;
    private final PasswordEncoder passwords;
    private final AuditLog audit;
    private final ApplicationEventPublisher publisher;
    private final boolean mail;
    private final String dummy;

    public AuthService(
            AuthSettings settings,
            UserRepository users,
            RoleRepository roles,
            TokenRepository store,
            TokenService tokens,
            PasswordEncoder passwords,
            AuditLog audit,
            ApplicationEventPublisher publisher,
            Optional<MailService> mail) {
        this.settings = settings;
        this.users = users;
        this.roles = roles;
        this.store = store;
        this.tokens = tokens;
        this.passwords = passwords;
        this.audit = audit;
        this.publisher = publisher;
        this.mail = mail.isPresent();
        this.dummy = passwords.encode(TokenService.random());
        if (settings.verification() && !this.mail)
            throw new IllegalStateException("Email verification requires MAIL_ENABLED=true");
    }

    private void validate(String password) {
        if (password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
            throw Problem.invalid();
    }

    public UserResponse register(Register r) {
        if (!settings.registration()) throw Problem.denied();
        validate(r.password());
        var u = new User(r.email(), passwords.encode(r.password()), r.firstName(), r.lastName());
        u.getRoles()
                .add(
                        roles.findByName("USER")
                                .orElseThrow(() -> new IllegalStateException("Run make seed")));
        if (!settings.verification()) u.status(User.Status.ACTIVE);
        users.saveAndFlush(u);
        if (settings.verification()) challenge(u, true);
        else notify(u, true);
        audit.record(u.getId(), "REGISTER", u.getId());
        return AccountMapper.user(u);
    }

    @Transactional(noRollbackFor = Problem.class)
    public Tokens login(Login r) {
        validate(r.password());
        var user = users.lockByEmail(r.email().toLowerCase(Locale.ROOT)).orElse(null);
        if (!passwords.matches(r.password(), user == null ? dummy : user.passwordHash())
                || user == null
                || user.getStatus() != User.Status.ACTIVE) {
            audit.record(null, "LOGIN_FAILED", user == null ? null : user.getId());
            throw Problem.unauthorized();
        }
        audit.record(user.getId(), "LOGIN", user.getId());
        return tokens.login(user);
    }

    public void request(String email, boolean verification) {
        if (!mail) return;
        users.lockByEmail(email.toLowerCase(Locale.ROOT))
                .filter(u ->
                        u.getStatus() == (verification ? User.Status.PENDING : User.Status.ACTIVE))
                .ifPresent(u -> challenge(u, verification));
    }

    private void challenge(User user, boolean verify) {
        String raw = TokenService.random();
        String purpose = verify ? "VERIFY" : "RESET";
        store.challenge(
                user.getId(),
                purpose,
                TokenService.digest(raw),
                Instant.now().plus(verify ? Duration.ofHours(24) : Duration.ofMinutes(15)));
        String link =
                settings.frontend()
                        + (verify ? "/verify-email" : "/reset-password")
                        + "#token="
                        + raw;
        String subject = verify ? "Verify your email" : "Reset your password";
        publisher.publishEvent(
                new EmailEvent(
                        user.getEmail(),
                        subject,
                        subject + ": " + link,
                        MailTemplate.valueOf(purpose),
                        Map.of(
                                "name",
                                user.getFirstName(),
                                "actionUrl",
                                link,
                                "expiresIn",
                                verify ? "24 hours" : "15 minutes")));
    }

    private User consume(String raw, boolean verify) {
        String hash = TokenService.digest(raw);
        User u = tokens.owner(hash, false);
        if (u.getStatus() != (verify ? User.Status.PENDING : User.Status.ACTIVE)
                || !store.consume(hash, verify ? "VERIFY" : "RESET")) throw Problem.unauthorized();
        return u;
    }

    public void verify(String raw) {
        User u = consume(raw, true);
        u.verify();
        notify(u, true);
        audit.record(u.getId(), "VERIFY", u.getId());
    }

    public void reset(Reset r) {
        update(consume(r.token(), false), r.password());
    }

    public void change(UUID id, Change r) {
        validate(r.currentPassword());
        User u = users.lock(id).orElseThrow(Problem::unauthorized);
        if (!passwords.matches(r.currentPassword(), u.passwordHash())) throw Problem.unauthorized();
        update(u, r.password());
    }

    private void update(User u, String password) {
        validate(password);
        u.password(passwords.encode(password));
        store.revokeAll(u.getId());
        notify(u, false);
        audit.record(u.getId(), "PASSWORD_CHANGED", u.getId());
    }

    private void notify(User u, boolean welcome) {
        if (!mail) return;
        String title = welcome ? "Welcome" : "Your password changed";
        publisher.publishEvent(
                new EmailEvent(
                        u.getEmail(),
                        title,
                        title,
                        welcome ? MailTemplate.WELCOME : MailTemplate.PASSWORD_CHANGED,
                        Map.of("name", u.getFirstName())));
    }
}

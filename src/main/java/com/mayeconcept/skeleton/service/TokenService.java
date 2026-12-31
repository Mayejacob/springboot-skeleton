package com.mayeconcept.skeleton.service;

import com.mayeconcept.skeleton.common.exception.Problem;
import com.mayeconcept.skeleton.config.AuthSettings;
import com.mayeconcept.skeleton.dto.Contracts.Tokens;
import com.mayeconcept.skeleton.entity.User;
import com.mayeconcept.skeleton.repository.*;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TokenService {
    private final AuthSettings settings;
    private final UserRepository users;
    private final TokenRepository store;
    private final AuditLog audit;
    private final JwtEncoder encoder;
    private static final SecureRandom RANDOM = new SecureRandom();

    public TokenService(
            AuthSettings settings,
            UserRepository users,
            TokenRepository store,
            AuditLog audit,
            JwtEncoder encoder) {
        this.settings = settings;
        this.users = users;
        this.store = store;
        this.audit = audit;
        this.encoder = encoder;
    }

    static String random() {
        byte[] data = new byte[32];
        RANDOM.nextBytes(data);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(data);
    }

    static String digest(String raw) {
        try {
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    Tokens issue(User u, UUID family, Instant expiry) {
        var now = Instant.now();
        long seconds = settings.minutes() * 60L;
        var claims =
                JwtClaimsSet.builder()
                        .subject(u.getId().toString())
                        .issuer(settings.issuer())
                        .audience(List.of(settings.audience()))
                        .issuedAt(now)
                        .expiresAt(now.plusSeconds(seconds))
                        .id(UUID.randomUUID().toString())
                        .claim("ver", u.getAuthVersion())
                        .build();
        String raw = random();
        store.issue(u.getId(), family, digest(raw), expiry);
        return new Tokens(
                encoder.encode(JwtEncoderParameters.from(claims)).getTokenValue(), raw, seconds);
    }

    Tokens login(User user) {
        return issue(user, UUID.randomUUID(), Instant.now().plus(Duration.ofDays(settings.days())));
    }

    User owner(String digest, boolean refresh) {
        return store.owner(digest, refresh).flatMap(users::lock).orElseThrow(Problem::unauthorized);
    }

    @Transactional(noRollbackFor = Problem.class)
    public Tokens refresh(String raw) {
        String hash = digest(raw);
        var user = owner(hash, true);
        var session = store.session(hash);
        if (session == null
                || user.getStatus() != User.Status.ACTIVE
                || !session.expiresAt().isAfter(Instant.now())) throw Problem.unauthorized();
        if (session.used()) {
            store.revoke(session.family());
            audit.record(user.getId(), "REFRESH_REPLAY", user.getId());
            throw Problem.unauthorized();
        }
        store.markUsed(hash);
        return issue(user, session.family(), session.expiresAt());
    }

    @Transactional
    public void logout(String raw) {
        String hash = digest(raw);
        var u = store.owner(hash, true).flatMap(users::lock);
        if (u.isEmpty()) return;
        var session = store.session(hash);
        if (session != null) {
            store.revoke(session.family());
            audit.record(u.get().getId(), "LOGOUT", null);
        }
    }

    @Transactional
    public void logoutAll(UUID id) {
        var u = users.lock(id).orElseThrow(Problem::unauthorized);
        u.invalidate();
        store.revokeAll(id);
        audit.record(id, "LOGOUT_ALL", id);
    }
}

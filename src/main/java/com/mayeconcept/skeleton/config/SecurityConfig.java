package com.mayeconcept.skeleton.config;

import com.mayeconcept.skeleton.common.exception.GlobalExceptionHandler;
import com.nimbusds.jose.jwk.*;
import jakarta.servlet.http.HttpServletResponse;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.*;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.*;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableMethodSecurity
@EnableConfigurationProperties(AuthSettings.class)
public class SecurityConfig {
    @Bean
    PasswordEncoder passwords() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    JwtEncoder encoder(KeyProvider keys) {
        var key = new RSAKey.Builder(keys.key).privateKey(keys.secret).build();
        return new NimbusJwtEncoder(
                new com.nimbusds.jose.jwk.source.ImmutableJWKSet<>(new JWKSet(key)));
    }

    @Bean
    JwtDecoder decoder(KeyProvider keys, AuthSettings settings, JdbcTemplate db) {
        var decoder = NimbusJwtDecoder.withPublicKey(keys.key).build();
        var standard = JwtValidators.createDefaultWithIssuer(settings.issuer());
        decoder.setJwtValidator(jwt -> {
            var result = standard.validate(jwt);
            if (result.hasErrors()) return result;
            if (jwt.getExpiresAt() != null
                    && jwt.getExpiresAt().isAfter(java.time.Instant.now())
                    && jwt.getAudience() != null
                    && jwt.getAudience().contains(settings.audience())
                    && jwt.getSubject() != null
                    && jwt.getSubject()
                            .matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
                    && jwt.getClaim("ver") instanceof Number version
                    && Boolean.TRUE.equals(
                            db.queryForObject(
                                    "select exists(select 1 from users where id=? and status='ACTIVE' and auth_version=?)",
                                    Boolean.class,
                                    UUID.fromString(jwt.getSubject()),
                                    version.longValue())))
                return OAuth2TokenValidatorResult.success();
            return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token"));
        });
        return decoder;
    }

    public static void error(HttpServletResponse res, HttpStatus status, ObjectMapper mapper)
            throws java.io.IOException {
        res.setStatus(status.value());
        if (status == HttpStatus.UNAUTHORIZED) res.setHeader("WWW-Authenticate", "Bearer");
        res.setContentType("application/problem+json");
        mapper.writeValue(
                res.getOutputStream(), GlobalExceptionHandler.detail(status, status.name()));
    }

    @Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication
    SecurityFilterChain chain(
            HttpSecurity http,
            JdbcTemplate db,
            ObjectMapper mapper,
            @Value("${app.origins}") List<String> origins)
            throws Exception {
        var cors = new CorsConfiguration();
        cors.setAllowedOrigins(origins);
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Request-ID"));
        cors.setExposedHeaders(List.of("X-Request-ID", "Retry-After"));
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        org.springframework.security.web.AuthenticationEntryPoint unauthorized =
                (req, res, e) -> error(res, HttpStatus.UNAUTHORIZED, mapper);
        return http.csrf(c -> c.disable())
                .cors(c -> c.configurationSource(source))
                .sessionManagement(c -> c.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(c ->
                        c.requestMatchers(
                                        "/",
                                        "/postman.json",
                                        "/actuator/health",
                                        "/actuator/health/**",
                                        "/swagger-ui/**",
                                        "/swagger-ui.html",
                                        "/v3/api-docs/**")
                                .permitAll()
                                .requestMatchers(
                                        HttpMethod.POST,
                                        "/api/v1/auth/register",
                                        "/api/v1/auth/login",
                                        "/api/v1/auth/refresh",
                                        "/api/v1/auth/logout",
                                        "/api/v1/auth/verify-email",
                                        "/api/v1/auth/forgot-password",
                                        "/api/v1/auth/reset-password",
                                        "/api/v1/auth/resend-verification")
                                .permitAll()
                                .requestMatchers("/api/v1/**")
                                .authenticated()
                                .anyRequest()
                                .denyAll())
                .exceptionHandling(c ->
                        c.authenticationEntryPoint(unauthorized)
                                .accessDeniedHandler(
                                        (req, res, e) -> error(res, HttpStatus.FORBIDDEN, mapper)))
                .oauth2ResourceServer(c ->
                        c.authenticationEntryPoint(unauthorized)
                                .jwt(j ->
                                        j.jwtAuthenticationConverter(jwt -> authenticate(db, jwt))))
                .build();
    }

    private JwtAuthenticationToken authenticate(JdbcTemplate db, Jwt jwt) {
        String sql =
                """
                select distinct p.name from permissions p
                join role_permissions rp on rp.permission_id=p.id
                join user_roles ur on ur.role_id=rp.role_id
                where ur.user_id=?
                """;
        var permissions = db.queryForList(sql, String.class, UUID.fromString(jwt.getSubject()));
        var authorities = permissions.stream().map(SimpleGrantedAuthority::new).toList();
        return new JwtAuthenticationToken(jwt, authorities);
    }
}

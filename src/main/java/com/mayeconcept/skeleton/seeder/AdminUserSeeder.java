package com.mayeconcept.skeleton.seeder;

import com.mayeconcept.skeleton.entity.*;
import com.mayeconcept.skeleton.repository.*;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminUserSeeder implements DatabaseSeeder {
    private final Environment env;
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwords;

    public AdminUserSeeder(
            Environment env,
            UserRepository users,
            RoleRepository roles,
            PasswordEncoder passwords) {
        this.env = env;
        this.users = users;
        this.roles = roles;
        this.passwords = passwords;
    }

    public int getOrder() {
        return 2;
    }

    public void seed() {
        var email = env.getProperty("ADMIN_EMAIL", "").strip().toLowerCase(java.util.Locale.ROOT);
        if (email.isBlank()) return;
        var existing = users.findByEmail(email);
        if (existing.isPresent()) {
            if (existing.get().getRoles().stream()
                    .noneMatch(r -> r.getName().equals("SUPER_ADMIN")))
                throw new IllegalStateException("Administrator email already in use");
            return;
        }
        var password = env.getRequiredProperty("ADMIN_PASSWORD");
        if (password.isBlank()
                || password.length() < 12
                || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
                || !email.matches("[^@\\s]+@[^@\\s]+"))
            throw new IllegalArgumentException("Invalid administrator credentials");
        var user = new User(email, passwords.encode(password), "System", "Administrator");
        user.verify();
        user.getRoles().add(roles.findByName("SUPER_ADMIN").orElseThrow());
        users.save(user);
    }
}

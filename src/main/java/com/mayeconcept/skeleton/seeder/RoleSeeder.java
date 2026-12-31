package com.mayeconcept.skeleton.seeder;

import com.mayeconcept.skeleton.entity.*;
import com.mayeconcept.skeleton.repository.*;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class RoleSeeder implements DatabaseSeeder {
    private final PermissionRepository permissions;
    private final RoleRepository roles;

    public RoleSeeder(PermissionRepository permissions, RoleRepository roles) {
        this.permissions = permissions;
        this.roles = roles;
    }

    public int getOrder() {
        return 1;
    }

    public void seed() {
        for (String name : List.of("users:read", "users:update", "roles:manage"))
            if (permissions.findByName(name).isEmpty()) permissions.save(new Permission(name));
        var all = permissions.findAll();
        for (String name : List.of("SUPER_ADMIN", "ADMIN", "USER")) {
            if (roles.findByName(name).isPresent()) continue;
            var role = new Role(name);
            if (name.equals("SUPER_ADMIN")) role.getPermissions().addAll(all);
            if (name.equals("ADMIN"))
                all.stream()
                        .filter(p -> p.getName().startsWith("users:"))
                        .forEach(role.getPermissions()::add);
            roles.save(role);
        }
    }
}

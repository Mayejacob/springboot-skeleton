package com.mayeconcept.skeleton.repository;

import com.mayeconcept.skeleton.entity.Role;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<Role, UUID> {
    Optional<Role> findByName(String name);
}

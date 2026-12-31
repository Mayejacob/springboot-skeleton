package com.mayeconcept.skeleton.repository;

import com.mayeconcept.skeleton.entity.Permission;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PermissionRepository extends JpaRepository<Permission, UUID> {
    Optional<Permission> findByName(String name);
}

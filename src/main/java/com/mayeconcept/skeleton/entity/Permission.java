package com.mayeconcept.skeleton.entity;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "permissions")
public class Permission {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(unique = true, nullable = false, length = 80)
    private String name;

    protected Permission() {}

    public Permission(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
}

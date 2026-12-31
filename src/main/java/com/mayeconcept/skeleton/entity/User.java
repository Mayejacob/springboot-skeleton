package com.mayeconcept.skeleton.entity;

import com.mayeconcept.skeleton.common.persistence.BaseEntity;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.Locale;

@Entity
@Table(name = "users")
public class User extends BaseEntity {
    public enum Status {
        PENDING,
        ACTIVE,
        SUSPENDED
    }

    @Column(nullable = false, unique = true, length = 320)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false, length = 100)
    private String firstName;

    @Column(nullable = false, length = 100)
    private String lastName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private Status status = Status.PENDING;

    private Instant emailVerifiedAt;

    protected User() {}

    public User(String email, String passwordHash, String firstName, String lastName) {
        this.email = email.strip().toLowerCase(Locale.ROOT);
        this.passwordHash = passwordHash;
        this.firstName = firstName;
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    @ManyToMany
    @JoinTable(
            name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private java.util.Set<Role> roles = new java.util.HashSet<>();

    private long authVersion;

    public long getAuthVersion() {
        return authVersion;
    }

    public void invalidate() {
        authVersion++;
    }

    public java.util.Set<Role> getRoles() {
        return roles;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public Status getStatus() {
        return status;
    }

    public String passwordHash() {
        return passwordHash;
    }

    public void password(String hash) {
        passwordHash = hash;
        invalidate();
    }

    public void verify() {
        emailVerifiedAt = Instant.now();
        status = Status.ACTIVE;
    }

    public void status(Status value) {
        status = value;
        invalidate();
    }

    public void profile(String first, String last) {
        if (first != null) firstName = first;
        if (last != null) lastName = last;
    }
}

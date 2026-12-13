package ru.kpk.authservice.model;

import jakarta.persistence.*;
import java.util.UUID;
import java.time.Instant;

@Entity
@Table(name = "password_resets")
public class PasswordReset {
    @Id
    public String hash;
    @Column(nullable = false)
    public UUID userId;
    public Instant expiresAt;
    public Instant createdAt;
}

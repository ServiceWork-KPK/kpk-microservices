package ru.kpk.courses_service.model;

import jakarta.persistence.*;
import java.util.UUID;
import java.util.List;
import java.time.LocalDateTime;

@Entity
@Table(name = "certificates")
public class CertificateDocument {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;
    @Column(nullable = false, unique = true) public UUID enrollmentId;
    @Column(nullable = false) public UUID userId;
    @Column(nullable = false, unique = true) public String number;
    public String fileKey;
    public String courseTitle;
    public LocalDateTime issuedAt;
}

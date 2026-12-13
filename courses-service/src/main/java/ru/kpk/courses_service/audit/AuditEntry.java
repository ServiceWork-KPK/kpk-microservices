package ru.kpk.courses_service.audit;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_entries", indexes = @Index(columnList = "occurred_at"))
public class AuditEntry {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;
    public UUID actorId;
    public String subject;
    public String action;
    public String outcome;
    @Column(name = "occurred_at", nullable = false)
    public Instant occurredAt;
}

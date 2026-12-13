package ru.kpk.payment_service.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "refunds")
public class Refund {
    @Id
    public UUID id;
    @jakarta.persistence.Column(nullable = false, unique = true)
    public UUID transactionId;
    public String status;
    public UUID reviewedBy;
    public BigDecimal amount;
    public String providerRef;
    public Instant createdAt;
}

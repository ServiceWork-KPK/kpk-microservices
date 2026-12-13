package ru.kpk.payment_service.model;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "invoices")
public class Invoice {
    @Id
    public UUID number;
    @jakarta.persistence.Column(nullable = false, unique = true)
    public UUID transactionId;
    public String documentRef;
    public BigDecimal amount;
    public String currency;
    public Instant issuedAt;
}

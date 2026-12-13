package ru.kpk.payment_service.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "transactions")
public class Payment {
    @Id
    public UUID id;
    @Column(nullable = false, unique = true)
    public UUID enrollmentId;
    @Column(nullable = false)
    public UUID userId;
    @Column(nullable = false)
    public UUID courseId;
    @Column(nullable = false, precision = 12, scale = 2)
    public BigDecimal amount;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    public Status status;
    public String providerRef;
    @Enumerated(EnumType.STRING)
    public ProviderStatus providerStatus;
    @Enumerated(EnumType.STRING)
    public ReviewStatus reviewStatus;
    public String paymentUrl;
    public String reviewComment;
    public UUID reviewedBy;
    public Instant createdAt;
    public Instant paidAt;
    @Enumerated(EnumType.STRING)
    public RefundRequestStatus refundRequestStatus;
    @Column(length = 1000)
    public String refundReason;
    public Instant refundRequestedAt;
    @Column(length = 1000)
    public String refundDecisionComment;
    public Boolean refundAccessPending;

    public enum ProviderStatus { PENDING, PAID, FAILED, REFUNDED }
    public enum ReviewStatus { PENDING, APPROVED, REJECTED }
    public enum Status { PENDING, PENDING_REVIEW, APPROVED, REJECTED, FAILED, REFUNDED }
    public enum RefundRequestStatus { REQUESTED, DECLINED, FULFILLED }
}

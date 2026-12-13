package ru.kpk.courses_service.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "enrollments")
public class Enrollment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "course_id", nullable = false)
    private Course course;

    @Column(name = "payment_id")
    private UUID paymentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EnrollmentStatus status;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    private UUID flowId;
    @Column(precision = 12, scale = 2)
    private java.math.BigDecimal agreedPrice;
    private String studentName;
    private LocalDateTime completedAt;
    private java.time.Instant lmsUpdatedAt;
    public java.time.Instant getLmsUpdatedAt() { return lmsUpdatedAt; }
    public void setLmsUpdatedAt(java.time.Instant lmsUpdatedAt) { this.lmsUpdatedAt = lmsUpdatedAt; }

    public UUID getFlowId() { return flowId; }
    public void setFlowId(UUID flowId) { this.flowId = flowId; }
    public java.math.BigDecimal getAgreedPrice() { return agreedPrice; }
    public void setAgreedPrice(java.math.BigDecimal agreedPrice) { this.agreedPrice = agreedPrice; }
    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    public Enrollment() {}

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (status == null) {
            status = EnrollmentStatus.PENDING_PAYMENT;
        }
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID userId) { this.userId = userId; }
    public Course getCourse() { return course; }
    public void setCourse(Course course) { this.course = course; }
    public UUID getPaymentId() { return paymentId; }
    public void setPaymentId(UUID paymentId) { this.paymentId = paymentId; }
    public EnrollmentStatus getStatus() { return status; }
    public void setStatus(EnrollmentStatus status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

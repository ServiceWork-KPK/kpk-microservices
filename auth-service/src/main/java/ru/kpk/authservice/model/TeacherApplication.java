package ru.kpk.authservice.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "teacher_applications")
public class TeacherApplication {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String qualification;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "application_works", joinColumns = @JoinColumn(name = "application_id"))
    @Column(name = "work_link", nullable = false)
    private List<String> works;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ApplicationStatus status;

    @Column(name = "reviewer_id")
    private UUID reviewerId;

    @Column(name = "decision_at")
    private LocalDateTime decisionAt;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @Version
    @Column(columnDefinition = "bigint default 0", nullable = false)
    private Long version;

    public TeacherApplication() {}

    public UUID getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getQualification() { return qualification; }
    public void setQualification(String qualification) { this.qualification = qualification; }
    public List<String> getWorks() { return works; }
    public void setWorks(List<String> works) { this.works = works; }
    public ApplicationStatus getStatus() { return status; }
    public void setStatus(ApplicationStatus status) { this.status = status; }
    public UUID getReviewerId() { return reviewerId; }
    public void setReviewerId(UUID reviewerId) { this.reviewerId = reviewerId; }
    public LocalDateTime getDecisionAt() { return decisionAt; }
    public void setDecisionAt(LocalDateTime decisionAt) { this.decisionAt = decisionAt; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
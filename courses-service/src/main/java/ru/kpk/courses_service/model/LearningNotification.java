package ru.kpk.courses_service.model;

import jakarta.persistence.*;
import java.util.UUID;
import java.util.List;
import java.time.LocalDateTime;

@Entity
@Table(name = "learning_notifications")
public class LearningNotification {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;
    @Column(nullable = false) public UUID userId;
    public UUID enrollmentId;
    @Column(length = 800) public String message;
    public LocalDateTime createdAt;
}

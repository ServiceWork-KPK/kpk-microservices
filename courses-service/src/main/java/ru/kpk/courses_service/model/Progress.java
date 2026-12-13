package ru.kpk.courses_service.model;

import jakarta.persistence.*;
import java.util.UUID;
import java.util.List;
import java.time.LocalDateTime;

@Entity
@Table(name = "progress", uniqueConstraints = @UniqueConstraint(columnNames = {"enrollment_id", "lesson_id"}))
public class Progress {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;
    @Column(name = "enrollment_id", nullable = false) public UUID enrollmentId;
    @Column(name = "lesson_id", nullable = false) public UUID lessonId;
    public LocalDateTime completedAt;
    public Boolean attended;
    public Integer grade;
}

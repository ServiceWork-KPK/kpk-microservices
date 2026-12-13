package ru.kpk.courses_service.model;

import jakarta.persistence.*;
import java.util.UUID;
import java.util.List;
import java.time.LocalDateTime;

@Entity
@Table(name = "test_results")
public class TestResult {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;
    @Column(nullable = false) public UUID enrollmentId;
    @Column(nullable = false) public UUID testId;
    public int score;
    public boolean passed;
    public boolean confirmed;
    public LocalDateTime completedAt;
}

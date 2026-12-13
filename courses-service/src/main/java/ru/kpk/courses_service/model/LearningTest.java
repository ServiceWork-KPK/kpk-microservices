package ru.kpk.courses_service.model;

import jakarta.persistence.*;
import java.util.UUID;
import java.util.List;
import java.time.LocalDateTime;

@Entity
@Table(name = "tests")
public class LearningTest {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;
    @Column(nullable = false, unique = true) public UUID courseId;
    public String title;
    public int passingScore;
    @Column(nullable = false) public int questionCount;
}

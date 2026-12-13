package ru.kpk.courses_service.model;

import jakarta.persistence.*;
import java.util.UUID;
import java.util.List;
import java.time.LocalDateTime;

@Entity
@Table(name = "test_questions")
public class TestQuestion {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;
    @Column(nullable = false) public UUID testId;
    public int orderNumber;
    @Column(length = 2000) public String text;
    @ElementCollection(fetch = FetchType.EAGER)
    @OrderColumn(name = "option_number")
    @Column(length = 1000)
    public List<String> options;
    public int answer;
}

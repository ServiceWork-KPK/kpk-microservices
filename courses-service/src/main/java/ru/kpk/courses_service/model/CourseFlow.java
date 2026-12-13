package ru.kpk.courses_service.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "course_flows")
public class CourseFlow {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;
    @Column(nullable = false)
    public UUID courseId;
    public String title;
    public LocalDate startsOn;
    public LocalDate endsOn;
    public int capacity;
    @Enumerated(EnumType.STRING)
    public Format format;

    public enum Format { IN_PERSON, ONLINE_SCHEDULED, ONLINE_SELF_PACED, HYBRID }
}

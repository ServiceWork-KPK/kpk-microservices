package ru.kpk.authservice.dto;

import ru.kpk.authservice.model.ApplicationStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class TeacherApplicationResponse {
    private UUID id;
    private String userEmail;
    private String qualification;
    private List<String> works;
    private ApplicationStatus status;
    private LocalDateTime decisionAt;
    private String comment;

    public TeacherApplicationResponse(UUID id, String userEmail, String qualification,
                                      List<String> works, ApplicationStatus status,
                                      LocalDateTime decisionAt, String comment) {
        this.id = id;
        this.userEmail = userEmail;
        this.qualification = qualification;
        this.works = works;
        this.status = status;
        this.decisionAt = decisionAt;
        this.comment = comment;
    }

    public UUID getId() { return id; }
    public String getUserEmail() { return userEmail; }
    public String getQualification() { return qualification; }
    public List<String> getWorks() { return works; }
    public ApplicationStatus getStatus() { return status; }
    public LocalDateTime getDecisionAt() { return decisionAt; }
    public String getComment() { return comment; }
}
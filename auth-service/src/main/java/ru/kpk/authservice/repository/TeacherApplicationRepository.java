package ru.kpk.authservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.authservice.model.ApplicationStatus;
import ru.kpk.authservice.model.TeacherApplication;

import java.util.List;
import java.util.UUID;

public interface TeacherApplicationRepository extends JpaRepository<TeacherApplication, UUID> {
    List<TeacherApplication> findAllByStatus(ApplicationStatus status);
    List<TeacherApplication> findAllByUserId(UUID userId);
}
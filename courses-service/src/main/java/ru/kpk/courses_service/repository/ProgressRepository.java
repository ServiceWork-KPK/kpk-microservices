package ru.kpk.courses_service.repository;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.courses_service.model.Progress;

public interface ProgressRepository extends JpaRepository<Progress, UUID> {
    Optional<Progress> findByEnrollmentIdAndLessonId(UUID enrollmentId, UUID lessonId);
    List<Progress> findAllByEnrollmentId(UUID enrollmentId);
}

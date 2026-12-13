package ru.kpk.courses_service.repository;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.courses_service.model.LearningNotification;

public interface LearningNotificationRepository extends JpaRepository<LearningNotification, UUID> {
    boolean existsByEnrollmentIdAndMessage(UUID enrollmentId, String message);
    List<LearningNotification> findAllByUserIdOrderByCreatedAtDesc(UUID userId);
}

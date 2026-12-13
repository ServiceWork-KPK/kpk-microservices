package ru.kpk.courses_service.repository;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.courses_service.model.LearningTest;

public interface LearningTestRepository extends JpaRepository<LearningTest, UUID> {
    Optional<LearningTest> findByCourseId(UUID courseId);
}

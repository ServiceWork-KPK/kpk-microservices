package ru.kpk.courses_service.repository;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.courses_service.model.TestResult;

public interface TestResultRepository extends JpaRepository<TestResult, UUID> {
    List<TestResult> findAllByEnrollmentIdOrderByCompletedAtDesc(UUID enrollmentId);
    Optional<TestResult> findFirstByEnrollmentIdAndPassedTrueOrderByCompletedAtDesc(UUID enrollmentId);
}

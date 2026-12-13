package ru.kpk.courses_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.courses_service.model.Enrollment;
import ru.kpk.courses_service.model.EnrollmentStatus;

import java.util.List;
import java.util.UUID;

public interface EnrollmentRepository extends JpaRepository<Enrollment, UUID> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select e from Enrollment e where e.id = :id")
    java.util.Optional<Enrollment> lock(UUID id);

    java.util.Optional<Enrollment> findFirstByUserIdAndCourseIdAndFlowIdAndStatusNotOrderByCreatedAtDesc(
            UUID userId, UUID courseId, UUID flowId, EnrollmentStatus status);
    long countByCourseIdAndFlowIdAndStatusNot(UUID courseId, UUID flowId, EnrollmentStatus status);
    List<Enrollment> findAllByFlowIdAndStatus(UUID flowId, EnrollmentStatus status);
    List<Enrollment> findAllByUserId(UUID userId);
    List<Enrollment> findAllByCourseId(UUID courseId);
}

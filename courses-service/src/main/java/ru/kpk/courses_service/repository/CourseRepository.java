package ru.kpk.courses_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.courses_service.model.Course;

import java.util.UUID;

public interface CourseRepository extends JpaRepository<Course, UUID> {
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select c from Course c where c.id = :id")
    java.util.Optional<Course> lock(UUID id);
    java.util.List<Course> findAllByTeacherId(UUID teacherId);
    java.util.List<Course> findAllByStatus(ru.kpk.courses_service.model.CourseStatus status);

}

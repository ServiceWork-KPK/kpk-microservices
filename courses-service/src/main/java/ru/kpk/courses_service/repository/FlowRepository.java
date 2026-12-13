package ru.kpk.courses_service.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.courses_service.model.CourseFlow;

public interface FlowRepository extends JpaRepository<CourseFlow, UUID> {
    List<CourseFlow> findAllByCourseIdOrderByStartsOn(UUID courseId);
    List<CourseFlow> findAllByStartsOn(java.time.LocalDate startsOn);
}

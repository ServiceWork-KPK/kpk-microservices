package ru.kpk.courses_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.courses_service.model.Lesson;

import java.util.List;
import java.util.UUID;

public interface LessonRepository extends JpaRepository<Lesson, UUID> {
    List<Lesson> findAllByModuleIdOrderBySortOrderAsc(UUID moduleId);
}

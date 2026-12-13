package ru.kpk.courses_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.courses_service.model.Module;

import java.util.List;
import java.util.UUID;

public interface ModuleRepository extends JpaRepository<Module, UUID> {
    List<Module> findAllByCourseIdOrderBySortOrderAsc(UUID courseId);
}

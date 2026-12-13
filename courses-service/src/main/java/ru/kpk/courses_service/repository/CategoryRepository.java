package ru.kpk.courses_service.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.courses_service.model.Category;

public interface CategoryRepository extends JpaRepository<Category, String> {}

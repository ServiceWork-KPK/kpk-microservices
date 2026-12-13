package ru.kpk.courses_service.repository;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.kpk.courses_service.model.TestQuestion;

public interface TestQuestionRepository extends JpaRepository<TestQuestion, UUID> {
    List<TestQuestion> findAllByTestIdOrderByOrderNumber(UUID testId);
}

package ru.kpk.courses_service.service;

import org.springframework.stereotype.Service;
import ru.kpk.courses_service.model.Course;
import ru.kpk.courses_service.model.Lesson;
import ru.kpk.courses_service.model.Module;
import ru.kpk.courses_service.repository.CourseRepository;
import ru.kpk.courses_service.repository.LessonRepository;
import ru.kpk.courses_service.repository.ModuleRepository;

import java.util.List;
import java.util.UUID;

@Service
public class ModuleLessonService {

    private final CourseRepository courseRepository;
    private final ModuleRepository moduleRepository;
    private final LessonRepository lessonRepository;

    public ModuleLessonService(CourseRepository courseRepository,
                               ModuleRepository moduleRepository,
                               LessonRepository lessonRepository) {
        this.courseRepository = courseRepository;
        this.moduleRepository = moduleRepository;
        this.lessonRepository = lessonRepository;
    }

    public Module addModule(UUID courseId, String title, int sortOrder) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new RuntimeException("Курс не найден"));

        if (title == null || title.isBlank()) {
            throw new RuntimeException("Название модуля не может быть пустым");
        }

        Module module = new Module();
        module.setCourse(course);
        module.setTitle(title);
        module.setSortOrder(sortOrder);
        return moduleRepository.save(module);
    }

    public Lesson addLesson(UUID moduleId, String title, List<String> materials, int sortOrder) {
        Module module = moduleRepository.findById(moduleId)
                .orElseThrow(() -> new RuntimeException("Модуль не найден"));

        if (title == null || title.isBlank()) {
            throw new RuntimeException("Название урока не может быть пустым");
        }

        Lesson lesson = new Lesson();
        lesson.setModule(module);
        lesson.setTitle(title);
        lesson.setMaterials(materials);
        lesson.setSortOrder(sortOrder);
        return lessonRepository.save(lesson);
    }
}

package ru.kpk.courses_service.service;

import org.springframework.stereotype.Service;
import ru.kpk.courses_service.dto.CourseRequest;
import ru.kpk.courses_service.model.Course;
import ru.kpk.courses_service.model.CourseStatus;
import ru.kpk.courses_service.repository.CourseRepository;

import java.util.List;
import java.util.UUID;

@Service
public class CourseService {

    private final CourseRepository courseRepository;
    @org.springframework.beans.factory.annotation.Autowired
    private ru.kpk.courses_service.audit.AuditLog audit;

    public CourseService(CourseRepository courseRepository) {
        this.courseRepository = courseRepository;
    }

    public Course createCourse(UUID teacherId, CourseRequest request) {
        Course course = new Course();
        course.setTeacherId(teacherId);
        setDetails(course, request);
        course.setStatus(request.getStatus() != null
                ? CourseStatus.valueOf(request.getStatus()) : CourseStatus.DRAFT);
        return courseRepository.save(course);
    }

    private void setDetails(Course course, CourseRequest request) {
        if (request.getTitle() == null || request.getTitle().isBlank()) {
            throw new IllegalArgumentException("Название курса не может быть пустым");
        }
        if (request.getPrice() == null || request.getPrice().compareTo(java.math.BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Цена не может быть отрицательной");
        }
        if (request.getDuration() == null || request.getDuration() <= 0) {
            throw new IllegalArgumentException("Длительность должна быть положительной");
        }

        if (request.getTitle().length() > 500 || request.getPrice().scale() > 2
                || request.getPrice().precision() - request.getPrice().scale() > 10
                || (request.getCapacity() != null && request.getCapacity() <= 0)
                || (request.getDescription() != null && request.getDescription().length() > 8000)
                || (request.getCategory() != null && request.getCategory().length() > 255)) {
            throw new IllegalArgumentException("Проверьте цену, лимит мест и длину текстовых полей");
        }
        course.setDescription(request.getDescription());
        course.setCategory(request.getCategory());
        course.setTitle(request.getTitle());
        course.setPrice(request.getPrice());
        course.setDuration(request.getDuration());
        course.setCapacity(request.getCapacity());

    }

    public Course read(UUID id) {
        return courseRepository.findById(id).orElseThrow(() ->
                new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
    }

    public Course owned(UUID id, ru.kpk.courses_service.config.ServiceAccess.Actor actor) {
        var course = read(id);
        requireOwner(course, actor);
        return course;
    }

    public void requireOwner(Course course, ru.kpk.courses_service.config.ServiceAccess.Actor actor) {
        if ("TEACHER".equals(actor.role()) && actor.id().equals(course.getTeacherId())) return;
        actor.require("ADMIN");
    }

    public void requireTeachingOwner(Course course, ru.kpk.courses_service.config.ServiceAccess.Actor actor) {
        actor.require("TEACHER");
        requireOwner(course, actor);
    }

    @org.springframework.transaction.annotation.Transactional
    public Course update(UUID id, CourseRequest request,
                         ru.kpk.courses_service.config.ServiceAccess.Actor actor) {
        var course = owned(id, actor);
        setDetails(course, request);
        return courseRepository.save(course);
    }

    @org.springframework.transaction.annotation.Transactional
    public Course move(UUID id, CourseStatus status, String comment,
                       ru.kpk.courses_service.config.ServiceAccess.Actor actor) {
        var course = owned(id, actor);
        var current = course.getStatus();
        if (current == status) return course;
        switch (status) {
            case PUBLISHED, REJECTED -> {
                actor.require("ADMIN");
                if (current != CourseStatus.PENDING_MODERATION) throw invalidTransition();
            }
            case PENDING_MODERATION -> {
                if (current == CourseStatus.PUBLISHED) throw invalidTransition();
            }
            case HIDDEN -> { }
            default -> throw invalidTransition();
        }
        if (comment != null && comment.length() > 255) {
            throw new IllegalArgumentException("Комментарий должен содержать до 255 символов");
        }
        if (status == CourseStatus.REJECTED && (comment == null || comment.isBlank())) {
            throw new IllegalArgumentException("Укажите причину отклонения");
        }
        course.setStatus(status);
        course.setModerationComment(comment);
        audit.add(actor.id(), id.toString(), "COURSE_STATUS", status.name());
        return courseRepository.save(course);
    }

    private org.springframework.web.server.ResponseStatusException invalidTransition() {
        return new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,
                "Недопустимый статус курса");
    }

    public List<Course> myCourses(ru.kpk.courses_service.config.ServiceAccess.Actor actor) {
        actor.require("TEACHER", "ADMIN");
        return courseRepository.findAllByTeacherId(actor.id());
    }

    public List<Course> adminCourses(CourseStatus status, ru.kpk.courses_service.config.ServiceAccess.Actor actor) {
        actor.require("ADMIN");
        return status == null ? courseRepository.findAll() : courseRepository.findAllByStatus(status);
    }

    public List<Course> getPublishedCourses() {
        return courseRepository.findAllByStatus(CourseStatus.PUBLISHED);
    }
}

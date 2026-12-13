package ru.kpk.courses_service.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.kpk.courses_service.config.ServiceAccess;
import ru.kpk.courses_service.dto.CourseRequest;
import ru.kpk.courses_service.model.*;
import ru.kpk.courses_service.repository.CategoryRepository;
import ru.kpk.courses_service.repository.EnrollmentRepository;
import ru.kpk.courses_service.repository.FlowRepository;
import ru.kpk.courses_service.service.CourseService;

@RestController
public class CourseController {
    private final CourseService courses;
    private final ServiceAccess access;
    private final FlowRepository flows;
    private final CategoryRepository categories;
    private final ru.kpk.courses_service.audit.AuditLog audit;
    private final EnrollmentRepository enrollments;

    public CourseController(CourseService courses, ServiceAccess access, FlowRepository flows,
                            CategoryRepository categories, EnrollmentRepository enrollments,
                            ru.kpk.courses_service.audit.AuditLog audit) {
        this.courses = courses;
        this.access = access;
        this.flows = flows;
        this.categories = categories;
        this.enrollments = enrollments;
        this.audit = audit;
    }

    @PostMapping("/courses")
    public Course create(@RequestHeader(value = "Authorization", required = false) String authorization, @RequestBody CourseRequest request) {
        var actor = access.authenticate(authorization);
        actor.require("TEACHER", "ADMIN");
        request.setStatus("DRAFT");
        return courses.createCourse(actor.id(), request);
    }

    @GetMapping({"/courses", "/courses/catalog"})
    public List<Course> catalog(@RequestParam(required = false) String q,
                                @RequestParam(required = false) String category,
                                @RequestParam(required = false) BigDecimal maxPrice,
                                @RequestParam(required = false) CourseFlow.Format format,
                                @RequestParam(required = false) LocalDate startsFrom) {
        return courses.getPublishedCourses().stream()
                .filter(c -> q == null || c.getTitle().toLowerCase(java.util.Locale.ROOT)
                        .contains(q.toLowerCase(java.util.Locale.ROOT)))
                .filter(c -> category == null || category.equals(c.getCategory()))
                .filter(c -> maxPrice == null || c.getPrice().compareTo(maxPrice) <= 0)
                .filter(c -> (format == null && startsFrom == null) || flows.findAllByCourseIdOrderByStartsOn(c.getId())
                        .stream().anyMatch(f -> (format == null || format == f.format)
                                && (startsFrom == null || !f.startsOn.isBefore(startsFrom))))
                .toList();
    }

    @GetMapping("/me/courses")
    public List<Course> mine(@RequestHeader(value = "Authorization", required = false) String authorization) {
        return courses.myCourses(access.authenticate(authorization));
    }

    @GetMapping("/admin/courses")
    public List<Course> adminCourses(@RequestHeader(value = "Authorization", required = false) String authorization,
                                    @RequestParam(required = false) CourseStatus status) {
        return courses.adminCourses(status, access.authenticate(authorization));
    }

    @GetMapping("/courses/{id}")
    public Course read(@RequestHeader(value = "Authorization", required = false) String authorization,
                       @PathVariable UUID id) {
        var course = courses.read(id);
        if (course.getStatus() != CourseStatus.PUBLISHED) {
            courses.requireOwner(course, access.authenticate(authorization));
        }
        return course;
    }

    @PutMapping("/courses/{id}")
    public Course update(@RequestHeader(value = "Authorization", required = false) String authorization,
                         @PathVariable UUID id, @RequestBody CourseRequest request) {
        return courses.update(id, request, access.authenticate(authorization));
    }

    @DeleteMapping("/courses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void hide(@RequestHeader(value = "Authorization", required = false) String authorization, @PathVariable UUID id) {
        courses.move(id, CourseStatus.HIDDEN, null, access.authenticate(authorization));
    }

    @PostMapping("/courses/{id}/moderation")
    public Course moderate(@RequestHeader(value = "Authorization", required = false) String authorization,
                           @PathVariable UUID id, @RequestBody Moderation request) {
        if (request.status() == null) throw new IllegalArgumentException("Укажите статус курса");
        return courses.move(id, request.status(), request.comment(), access.authenticate(authorization));
    }

    @GetMapping("/courses/{id}/flows")
    public List<FlowView> flows(@RequestHeader(value = "Authorization", required = false) String authorization,
                                @PathVariable UUID id) {
        read(authorization, id);
        return flows.findAllByCourseIdOrderByStartsOn(id).stream().map(flow -> new FlowView(flow,
                Math.max(0, flow.capacity - enrollments.countByCourseIdAndFlowIdAndStatusNot(
                        id, flow.id, EnrollmentStatus.REJECTED)))).toList();
    }

    @PostMapping("/courses/{id}/flows")
    public CourseFlow createFlow(@RequestHeader(value = "Authorization", required = false) String authorization,
                                 @PathVariable UUID id, @RequestBody CourseFlow request) {
        courses.owned(id, access.authenticate(authorization));
        if (request.title == null || request.title.isBlank() || request.title.length() > 255
                || request.startsOn == null || request.endsOn == null || request.endsOn.isBefore(request.startsOn)
                || request.capacity <= 0 || request.format == null) {
            throw new IllegalArgumentException("Укажите название, даты, формат и число мест потока");
        }
        request.id = null;
        request.courseId = id;
        return flows.save(request);
    }

    @GetMapping("/categories")
    public List<Category> categories() { return categories.findAll(); }

    @PutMapping("/admin/categories/{name}")
    @org.springframework.transaction.annotation.Transactional
    public Category addCategory(@RequestHeader(value = "Authorization", required = false) String authorization, @PathVariable String name) {
        var admin = access.authenticate(authorization);
        admin.require("ADMIN");
        if (name.isBlank() || name.length() > 255) throw new IllegalArgumentException("Укажите название категории");
        var category = new Category();
        category.name = name;
        audit.add(admin.id(), name, "CATEGORY", "SAVED");
        return categories.save(category);
    }

    @DeleteMapping("/admin/categories/{name}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @org.springframework.transaction.annotation.Transactional
    public void removeCategory(@RequestHeader(value = "Authorization", required = false) String authorization, @PathVariable String name) {
        var admin = access.authenticate(authorization);
        admin.require("ADMIN");
        categories.deleteById(name);
        audit.add(admin.id(), name, "CATEGORY", "DELETED");
    }

    public record Moderation(CourseStatus status, String comment) {}
    public record FlowView(CourseFlow flow, long availableSeats) {}
}

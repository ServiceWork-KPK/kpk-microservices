package ru.kpk.courses_service.controller;

import java.nio.file.Files;
import java.util.List;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import ru.kpk.courses_service.config.ServiceAccess;
import ru.kpk.courses_service.model.*;
import ru.kpk.courses_service.service.*;
import ru.kpk.courses_service.service.LearningService.*;

@RestController
public class LearningController {
    private final ServiceAccess access;
    private final CourseService courses;
    private final ModuleLessonService structure;
    private final LearningService learning;
    private final LearningNotifications notifications;
    private final CertificateFiles files;

    public LearningController(ServiceAccess access, CourseService courses, ModuleLessonService structure,
                              LearningService learning, LearningNotifications notifications, CertificateFiles files) {
        this.access = access;
        this.courses = courses;
        this.structure = structure;
        this.learning = learning;
        this.notifications = notifications;
        this.files = files;
    }

    @PostMapping("/courses/{id}/modules")
    public ModuleView addModule(@RequestHeader(value = "Authorization", required = false) String token,
                                                   @PathVariable UUID id, @RequestBody Part part) {
        var actor = access.authenticate(token);
        courses.requireTeachingOwner(courses.read(id), actor);
        validate(part);
        var module = structure.addModule(id, part.title(), part.sortOrder());
        return new ModuleView(module.getId(), module.getTitle(), List.of());
    }

    @PostMapping("/modules/{id}/lessons")
    public LessonView addLesson(@RequestHeader(value = "Authorization", required = false) String token,
                            @PathVariable UUID id, @RequestBody Part part) {
        var actor = access.authenticate(token);
        courses.requireTeachingOwner(learning.module(id).getCourse(), actor);
        validate(part);
        var lesson = structure.addLesson(id, part.title(), part.materials() == null ? List.of() : part.materials(), part.sortOrder());
        return new LessonView(lesson.getId(), lesson.getTitle(), lesson.getMaterials());
    }

    @GetMapping("/courses/{id}/program")
    public List<ModuleView> program(@PathVariable UUID id) {
        if (courses.read(id).getStatus() != CourseStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return learning.structure(id, false);
    }

    @GetMapping("/courses/{id}/materials")
    public List<ModuleView> materials(@RequestHeader(value = "Authorization", required = false) String token, @PathVariable UUID id,
                                      @RequestParam(required = false) UUID enrollmentId) {
        return learning.materials(id, enrollmentId, access.authenticate(token));
    }

    @GetMapping("/courses/{id}/students")
    public List<Enrollment> students(@RequestHeader(value = "Authorization", required = false) String token, @PathVariable UUID id) {
        return learning.students(id, access.authenticate(token));
    }

    @PostMapping("/lessons/{id}/complete")
    public Progress complete(@RequestHeader(value = "Authorization", required = false) String token, @PathVariable UUID id,
                             @RequestParam UUID enrollmentId) {
        return learning.completeLesson(enrollmentId, id, access.authenticate(token));
    }

    @PutMapping("/enrollments/{id}/lessons/{lessonId}/attendance")
    public Progress attendance(@RequestHeader(value = "Authorization", required = false) String token, @PathVariable UUID id,
                               @PathVariable UUID lessonId, @RequestBody Attendance request) {
        return learning.recordLesson(id, lessonId, request, access.authenticate(token));
    }

    @PostMapping("/enrollments/{id}/lms/sync")
    public ProgressView sync(@RequestHeader(value = "Authorization", required = false) String token, @PathVariable UUID id) {
        return learning.sync(id, access.authenticate(token));
    }

    @GetMapping("/enrollments/{id}/progress")
    public ProgressView progress(@RequestHeader(value = "Authorization", required = false) String token, @PathVariable UUID id) {
        return learning.progress(id, access.authenticate(token));
    }

    @PostMapping("/courses/{id}/tests")
    public TestView createTest(@RequestHeader(value = "Authorization", required = false) String token, @PathVariable UUID id,
                               @RequestBody TestInput request) {
        return learning.createTest(id, request, access.authenticate(token));
    }

    @GetMapping("/courses/{id}/tests")
    public TestView courseTest(@RequestHeader(value = "Authorization", required = false) String token, @PathVariable UUID id,
                               @RequestParam(required = false) UUID enrollmentId) {
        return learning.testForCourse(id, enrollmentId, access.authenticate(token));
    }

    @GetMapping("/tests/{id}")
    public TestView test(@RequestHeader(value = "Authorization", required = false) String token, @PathVariable UUID id,
                         @RequestParam(required = false) UUID enrollmentId) {
        return learning.test(id, enrollmentId, access.authenticate(token));
    }

    @PostMapping("/tests/{id}/submit")
    public TestResult submit(@RequestHeader(value = "Authorization", required = false) String token, @PathVariable UUID id,
                             @RequestBody Submission request) {
        return learning.submit(id, request, access.authenticate(token));
    }

    @PostMapping("/enrollments/{id}/complete")
    public CertificateDocument confirm(@RequestHeader(value = "Authorization", required = false) String token, @PathVariable UUID id) {
        return learning.confirm(id, access.authenticate(token));
    }

    @GetMapping("/me/certificates")
    public List<CertificateDocument> certificates(@RequestHeader(value = "Authorization", required = false) String token) {
        return learning.certificates(access.authenticate(token).id());
    }

    @GetMapping("/me/notifications")
    public List<LearningNotification> notifications(@RequestHeader(value = "Authorization", required = false) String token) {
        return notifications.list(access.authenticate(token).id());
    }

    @GetMapping("/certificates/{id}")
    public ResponseEntity<FileSystemResource> certificate(@RequestHeader(value = "Authorization", required = false) String token, @PathVariable UUID id) {
        var document = learning.certificate(id, access.authenticate(token));
        var file = files.forDownload(document);
        if (!Files.isRegularFile(file)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header("Content-Disposition", "attachment; filename=" + document.fileKey)
                .body(new FileSystemResource(file));
    }

    private void validate(Part part) {
        if (part.title() == null || part.title().isBlank() || part.title().length() > 500 || part.sortOrder() < 0
                || (part.materials() != null && part.materials().stream().anyMatch(x -> x == null || x.length() > 255))) {
            throw new IllegalArgumentException("Проверьте название, порядок и ссылки на материалы");
        }
    }

    public record Part(String title, int sortOrder, List<String> materials) {}
}

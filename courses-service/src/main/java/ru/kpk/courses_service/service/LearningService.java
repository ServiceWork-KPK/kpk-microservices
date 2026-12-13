package ru.kpk.courses_service.service;

import java.time.LocalDateTime;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.kpk.courses_service.config.ServiceAccess.Actor;
import ru.kpk.courses_service.model.*;
import ru.kpk.courses_service.repository.*;

@Service
public class LearningService {
    private final CourseService courses;
    private final EnrollmentService enrollmentService;
    private final EnrollmentRepository enrollments;
    private final ModuleRepository modules;
    private final LessonRepository lessons;
    private final ProgressRepository progress;
    private final LearningTestRepository tests;
    private final TestQuestionRepository questions;
    private final TestResultRepository results;
    private final CertificateDocumentRepository certificates;
    private final CertificateFiles files;
    private final LmsClient lms;
    private final org.springframework.context.ApplicationEventPublisher events;
    private final ru.kpk.courses_service.audit.AuditLog audit;

    public LearningService(CourseService courses, EnrollmentService enrollmentService, EnrollmentRepository enrollments,
                           ModuleRepository modules, LessonRepository lessons, ProgressRepository progress,
                           LearningTestRepository tests, TestQuestionRepository questions, TestResultRepository results,
                           CertificateDocumentRepository certificates, CertificateFiles files, LmsClient lms,
                           org.springframework.context.ApplicationEventPublisher events, ru.kpk.courses_service.audit.AuditLog audit) {
        this.courses = courses;
        this.enrollmentService = enrollmentService;
        this.enrollments = enrollments;
        this.modules = modules;
        this.lessons = lessons;
        this.progress = progress;
        this.tests = tests;
        this.questions = questions;
        this.results = results;
        this.certificates = certificates;
        this.files = files;
        this.lms = lms;
        this.events = events;
        this.audit = audit;
    }

    public List<ModuleView> materials(UUID courseId, UUID enrollmentId, Actor actor) {
        var course = courses.read(courseId);
        if ("USER".equals(actor.role())) {
            var enrollment = enrollmentService.read(enrollmentId);
            verifyStudent(enrollment, actor, courseId);
            if (enrollment.getStatus() != EnrollmentStatus.COMPLETED) requireActive(enrollment);
        } else {
            courses.requireOwner(course, actor);
        }
        return structure(courseId, true);
    }

    public List<ModuleView> structure(UUID courseId, boolean includeMaterials) {
        return modules.findAllByCourseIdOrderBySortOrderAsc(courseId).stream()
                .map(module -> new ModuleView(module.getId(), module.getTitle(),
                        lessons.findAllByModuleIdOrderBySortOrderAsc(module.getId()).stream()
                                .map(lesson -> new LessonView(lesson.getId(), lesson.getTitle(), includeMaterials ? lesson.getMaterials() : List.of()))
                                .toList()))
                .toList();
    }

    public Lesson lesson(UUID id) {
        return lessons.findById(id).orElseThrow(() -> missing("Урок не найден"));
    }

    public ru.kpk.courses_service.model.Module module(UUID id) {
        return modules.findById(id).orElseThrow(() -> missing("Модуль не найден"));
    }

    public List<Enrollment> students(UUID courseId, Actor actor) {
        courses.owned(courseId, actor);
        return enrollments.findAllByCourseId(courseId);
    }

    @Transactional
    public Progress completeLesson(UUID enrollmentId, UUID lessonId, Actor actor) {
        var lesson = lesson(lessonId);
        var enrollment = enrollmentService.locked(enrollmentId);
        verifyStudent(enrollment, actor, lesson.getModule().getCourse().getId());
        var entry = entry(enrollmentId, lessonId);
        if (entry.completedAt == null) {
            requireActive(enrollment);
            entry.completedAt = LocalDateTime.now();
            progress.save(entry);
        }
        return entry;
    }

    @Transactional
    public Progress recordLesson(UUID enrollmentId, UUID lessonId, Attendance request, Actor actor) {
        var enrollment = enrollmentService.locked(enrollmentId);
        courses.requireOwner(enrollment.getCourse(), actor);
        requireActive(enrollment);
        if (!enrollment.getCourse().getId().equals(lesson(lessonId).getModule().getCourse().getId())) {
            throw missing("Урок отсутствует в курсе");
        }
        if (request.grade() != null && (request.grade() < 0 || request.grade() > 100)) {
            throw new IllegalArgumentException("Оценка должна быть от 0 до 100");
        }
        var entry = entry(enrollmentId, lessonId);
        entry.attended = request.attended();
        entry.grade = request.grade();
        return progress.save(entry);
    }

    private Progress entry(UUID enrollmentId, UUID lessonId) {
        return progress.findByEnrollmentIdAndLessonId(enrollmentId, lessonId).orElseGet(() -> {
            var entry = new Progress();
            entry.enrollmentId = enrollmentId;
            entry.lessonId = lessonId;
            return entry;
        });
    }

    public ProgressView progress(UUID id, Actor actor) {
        var enrollment = enrollmentService.read(id);
        if (!enrollment.getUserId().equals(actor.id())) courses.requireOwner(enrollment.getCourse(), actor);
        var entries = progress.findAllByEnrollmentId(id);
        long total = lessonIds(enrollment.getCourse().getId()).size();
        long completed = entries.stream().filter(p -> p.completedAt != null).count();
        return new ProgressView(total, completed, entries, results.findAllByEnrollmentIdOrderByCompletedAtDesc(id));
    }

    @Transactional
    public TestView createTest(UUID courseId, TestInput input, Actor actor) {
        courses.requireTeachingOwner(courses.read(courseId), actor);
        if (tests.findByCourseId(courseId).isPresent()) throw conflict("Итоговый тест уже существует");
        if (input.title() == null || input.title().isBlank() || input.title().length() > 255
                || input.passingScore() < 1 || input.passingScore() > 100
                || input.questions() == null || input.questions().isEmpty() || input.questions().size() > 100) {
            throw new IllegalArgumentException("Укажите название, проходной процент от 1 до 100 и вопросы");
        }
        var test = new LearningTest();
        test.courseId = courseId;
        test.title = input.title();
        test.passingScore = input.passingScore();
        test.questionCount = input.questions().size();
        tests.save(test);
        int order = 0;
        for (var item : input.questions()) {
            if (item == null || item.text() == null || item.text().isBlank() || item.text().length() > 2000
                    || item.options() == null || item.options().size() < 2 || item.options().size() > 15
                    || item.options().stream().anyMatch(o -> o == null || o.isBlank() || o.length() > 1000)
                    || item.answer() < 0 || item.answer() >= item.options().size()) {
                throw new IllegalArgumentException("Проверьте текст, варианты и индекс правильного ответа");
            }
            var question = new TestQuestion();
            question.testId = test.id;
            question.orderNumber = order++;
            question.text = item.text();
            question.options = item.options();
            question.answer = item.answer();
            questions.save(question);
        }
        return view(test);
    }

    public TestView testForCourse(UUID courseId, UUID enrollmentId, Actor actor) {
        var test = tests.findByCourseId(courseId).orElseThrow(() -> missing("Тест не найден"));
        return test(test.id, enrollmentId, actor);
    }

    public TestView test(UUID id, UUID enrollmentId, Actor actor) {
        var test = tests.findById(id).orElseThrow(() -> missing("Тест не найден"));
        if ("USER".equals(actor.role())) {
            var enrollment = enrollmentService.read(enrollmentId);
            verifyStudent(enrollment, actor, test.courseId);
            requireActive(enrollment);
            requireTheory(enrollment);
        } else {
            courses.owned(test.courseId, actor);
        }
        return view(test);
    }

    @Transactional
    public TestResult submit(UUID testId, Submission request, Actor actor) {
        var test = tests.findById(testId).orElseThrow(() -> missing("Тест не найден"));
        var enrollment = enrollmentService.locked(request.enrollmentId());
        verifyStudent(enrollment, actor, test.courseId);
        requireActive(enrollment);
        requireTheory(enrollment);
        var previous = results.findFirstByEnrollmentIdAndPassedTrueOrderByCompletedAtDesc(enrollment.getId());
        if (previous.isPresent()) return previous.get();
        var items = questions.findAllByTestIdOrderByOrderNumber(testId);
        if (request.answers() == null || request.answers().size() != items.size()) {
            throw new IllegalArgumentException("Ответьте на все вопросы");
        }
        int correct = 0;
        for (var item : items) {
            var answer = request.answers().get(item.id);
            if (answer == null || answer < 0 || answer >= item.options.size()) {
                throw new IllegalArgumentException("Некорректный вариант ответа");
            }
            if (answer == item.answer) correct++;
        }
        var result = new TestResult();
        result.enrollmentId = enrollment.getId();
        result.testId = testId;
        result.score = correct * 100 / items.size();
        result.passed = result.score >= test.passingScore;
        result.completedAt = LocalDateTime.now();
        return results.save(result);
    }

    @Transactional
    public CertificateDocument confirm(UUID id, Actor actor) {
        var enrollment = enrollmentService.locked(id);
        courses.requireOwner(enrollment.getCourse(), actor);
        if (enrollment.getStatus() == EnrollmentStatus.COMPLETED) {
            return certificates.findByEnrollmentId(id).orElseThrow(() -> missing("Сертификат не найден"));
        }
        requireActive(enrollment);
        requireTheory(enrollment);
        var result = results.findFirstByEnrollmentIdAndPassedTrueOrderByCompletedAtDesc(id)
                .orElseThrow(() -> conflict("Итоговый тест ещё не сдан"));
        result.confirmed = true;
        enrollment.setCompletedAt(LocalDateTime.now());
        enrollment.setStatus(EnrollmentStatus.COMPLETED);
        var certificate = files.issue(enrollment);
        audit.add(actor.id(), id.toString(), "CERTIFICATE", certificate.number);
        var context = new ru.kpk.courses_service.patterns.state.EnrollmentContext(events, enrollment);
        context.setCurrentState(new ru.kpk.courses_service.patterns.state.ActiveState());
        context.complete();
        return certificate;
    }

    @Transactional
    public ProgressView sync(UUID id, Actor actor) {
        var enrollment = enrollmentService.locked(id);
        courses.requireOwner(enrollment.getCourse(), actor);
        requireActive(enrollment);
        var snapshot = lms.fetch(enrollment);
        var updated = snapshot.updatedAt();
        if (updated == null || updated.isAfter(java.time.Instant.now().plusSeconds(60))) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Некорректная дата результата LMS");
        }
        if (enrollment.getLmsUpdatedAt() != null && !updated.isAfter(enrollment.getLmsUpdatedAt())) return progress(id, actor);
        var ids = lessonIds(enrollment.getCourse().getId());
        if (snapshot.completedLessonIds() == null || !ids.containsAll(snapshot.completedLessonIds())) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "LMS вернула уроки другого курса");
        }
        var when = LocalDateTime.ofInstant(updated, java.time.ZoneOffset.UTC);
        for (var lessonId : new HashSet<>(snapshot.completedLessonIds())) {
            var entry = entry(id, lessonId);
            if (entry.completedAt == null) {
                entry.completedAt = when;
                progress.save(entry);
            }
        }
        if (snapshot.score() != null) {
            var test = tests.findByCourseId(enrollment.getCourse().getId()).orElseThrow(() -> missing("Тест не найден"));
            if (!test.id.equals(snapshot.testId()) || snapshot.score() < 0 || snapshot.score() > 100) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Некорректный результат теста LMS");
            }
            requireTheory(enrollment);
            boolean duplicate = results.findAllByEnrollmentIdOrderByCompletedAtDesc(id).stream()
                    .anyMatch(r -> r.testId.equals(test.id) && r.score == snapshot.score());
            if (!duplicate) {
                var result = new TestResult();
                result.enrollmentId = id;
                result.testId = test.id;
                result.score = snapshot.score();
                result.passed = result.score >= test.passingScore;
                result.completedAt = when;
                results.save(result);
            }
        }
        enrollment.setLmsUpdatedAt(updated);
        return progress(id, actor);
    }

    public CertificateDocument certificate(UUID id, Actor actor) {
        var document = certificates.findById(id).orElseThrow(() -> missing("Сертификат не найден"));
        if (!document.userId.equals(actor.id())) actor.require("ADMIN");
        return document;
    }

    public List<CertificateDocument> certificates(UUID userId) {
        return certificates.findAllByUserIdOrderByIssuedAtDesc(userId);
    }

    private void requireTheory(Enrollment enrollment) {
        var ids = lessonIds(enrollment.getCourse().getId());
        var completed = progress.findAllByEnrollmentId(enrollment.getId()).stream()
                .filter(p -> p.completedAt != null).map(p -> p.lessonId).collect(java.util.stream.Collectors.toSet());
        if (!completed.containsAll(ids)) throw conflict("Сначала завершите все уроки");
    }

    private List<UUID> lessonIds(UUID courseId) {
        return modules.findAllByCourseIdOrderBySortOrderAsc(courseId).stream()
                .flatMap(module -> lessons.findAllByModuleIdOrderBySortOrderAsc(module.getId()).stream())
                .map(Lesson::getId).toList();
    }

    private TestView view(LearningTest test) {
        return new TestView(test.id, test.title, test.passingScore,
                questions.findAllByTestIdOrderByOrderNumber(test.id).stream()
                        .map(q -> new QuestionView(q.id, q.text, q.options)).toList());
    }

    private void verifyStudent(Enrollment enrollment, Actor actor, UUID courseId) {
        if (!enrollment.getUserId().equals(actor.id()) || !enrollment.getCourse().getId().equals(courseId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }

    private void requireActive(Enrollment enrollment) {
        if (enrollment.getStatus() != EnrollmentStatus.ACTIVE) throw conflict("Запись не активна");
    }

    private ResponseStatusException missing(String message) { return new ResponseStatusException(HttpStatus.NOT_FOUND, message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }

    public record ModuleView(UUID id, String title, List<LessonView> lessons) {}
    public record LessonView(UUID id, String title, List<String> materials) {}
    public record Attendance(Boolean attended, Integer grade) {}
    public record ProgressView(long total, long completed, List<Progress> lessons, List<TestResult> results) {}
    public record TestInput(String title, int passingScore, List<QuestionInput> questions) {}
    public record QuestionInput(String text, List<String> options, int answer) {}
    public record QuestionView(UUID id, String text, List<String> options) {}
    public record TestView(UUID id, String title, int passingScore, List<QuestionView> questions) {}
    public record Submission(UUID enrollmentId, Map<UUID, Integer> answers) {}
}

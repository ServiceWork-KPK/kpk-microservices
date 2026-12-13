package ru.kpk.courses_service.report;

import java.io.IOException;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.kpk.courses_service.config.ServiceAccess;
import ru.kpk.courses_service.model.Progress;
import ru.kpk.courses_service.repository.*;

@RestController
public class CourseReports {
    private final ServiceAccess access;
    private final EnrollmentRepository enrollments;
    private final ProgressRepository progress;
    private final FlowRepository flows;
    private final TestResultRepository results;
    private final CertificateDocumentRepository certificates;

    public CourseReports(ServiceAccess access, EnrollmentRepository enrollments, ProgressRepository progress,
                         FlowRepository flows, TestResultRepository results, CertificateDocumentRepository certificates) {
        this.access = access;
        this.enrollments = enrollments;
        this.progress = progress;
        this.flows = flows;
        this.results = results;
        this.certificates = certificates;
    }

    @GetMapping("/reports/enrollments")
    public ResponseEntity<byte[]> report(@RequestHeader(value = "Authorization", required = false) String token,
                                         @RequestParam(required = false) UUID courseId,
                                         @RequestParam(required = false) LocalDate from,
                                         @RequestParam(required = false) LocalDate to) throws IOException {
        var actor = access.authenticate(token);
        actor.require("ADMIN", "TEACHER");
        var report = new ExcelReport("enrollments", "Код курса", "Курс", "Поток", "Начало", "Окончание",
                "Слушатель", "Статус записи", "Посещено уроков", "Лучший результат, %", "Сертификат");
        var rows = courseId == null ? enrollments.findAll() : enrollments.findAllByCourseId(courseId);
        for (var entry : rows) {
            var course = entry.getCourse();
            if ("TEACHER".equals(actor.role()) && !actor.id().equals(course.getTeacherId())) continue;
            var date = entry.getCreatedAt().toLocalDate();
            if ((from != null && date.isBefore(from)) || (to != null && date.isAfter(to))) continue;
            var flow = entry.getFlowId() == null ? null : flows.findById(entry.getFlowId()).orElse(null);
            long attended = progress.findAllByEnrollmentId(entry.getId()).stream().filter(p -> Boolean.TRUE.equals(p.attended)).count();
            Integer score = results.findAllByEnrollmentIdOrderByCompletedAtDesc(entry.getId()).stream()
                    .map(r -> r.score).max(Integer::compareTo).orElse(null);
            report.add(course.getId(), course.getTitle(), flow == null ? null : flow.title,
                    flow == null ? null : flow.startsOn, flow == null ? null : flow.endsOn,
                    entry.getStudentName() == null ? entry.getUserId() : entry.getStudentName(), entry.getStatus(),
                    attended, score, certificates.findByEnrollmentId(entry.getId()).map(c -> c.number).orElse(null));
        }
        return report.response();
    }
}

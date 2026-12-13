package ru.kpk.authservice.report;

import java.io.IOException;
import java.time.LocalDate;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import ru.kpk.authservice.model.ApplicationStatus;
import ru.kpk.authservice.repository.TeacherApplicationRepository;

@RestController
public class AuthReports {
    private final TeacherApplicationRepository applications;

    public AuthReports(TeacherApplicationRepository applications) { this.applications = applications; }

    @GetMapping("/admin/reports/teacher-applications")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> report(@RequestParam(required = false) ApplicationStatus status,
                                          @RequestParam(required = false) LocalDate from,
                                          @RequestParam(required = false) LocalDate to) throws IOException {
        var report = new ExcelReport("teacher-applications", "Заявка", "Слушатель", "Статус", "Дата решения", "Комментарий");
        for (var entry : status == null ? applications.findAll() : applications.findAllByStatus(status)) {
            var date = entry.getDecisionAt() == null ? null : entry.getDecisionAt().toLocalDate();
            if ((from != null && (date == null || date.isBefore(from))) || (to != null && (date == null || date.isAfter(to)))) continue;
            report.add(entry.getId(), entry.getUser().getEmail(), entry.getStatus(), entry.getDecisionAt(), entry.getComment());
        }
        return report.response();
    }
}

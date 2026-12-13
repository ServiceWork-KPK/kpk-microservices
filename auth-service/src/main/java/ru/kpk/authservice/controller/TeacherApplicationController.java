package ru.kpk.authservice.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ru.kpk.authservice.dto.TeacherApplicationRequest;
import ru.kpk.authservice.dto.TeacherApplicationResponse;
import ru.kpk.authservice.model.User;
import ru.kpk.authservice.service.TeacherApplicationService;

import java.util.List;
import java.util.UUID;

@RestController
public class TeacherApplicationController {

    private final TeacherApplicationService applicationService;

    public TeacherApplicationController(TeacherApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    // Подача заявки (любой авторизованный пользователь)
    @PostMapping("/teacher/applications")
    public ResponseEntity<TeacherApplicationResponse> createApplication(
            @AuthenticationPrincipal User user,
            @RequestBody TeacherApplicationRequest request
    ) {
        return ResponseEntity.ok(applicationService.createApplication(user, request));
    }

    // Просмотр своих заявок и их статусов (любой авторизованный пользователь)
    @GetMapping("/teacher/applications/my")
    public ResponseEntity<List<TeacherApplicationResponse>> getMyApplications(
            @AuthenticationPrincipal User user
    ) {
        return ResponseEntity.ok(applicationService.getApplicationsByUser(user));
    }

    // Список заявок (только админ)
    @GetMapping("/admin/teacher/applications")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<TeacherApplicationResponse>> getAllApplications() {
        return ResponseEntity.ok(applicationService.getAllApplications());
    }

    // Одобрение (только админ)
    @PostMapping("/admin/teacher/applications/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TeacherApplicationResponse> approve(
            @PathVariable UUID id,
            @AuthenticationPrincipal User admin,
            @RequestParam(required = false, defaultValue = "") String comment
    ) {
        return ResponseEntity.ok(applicationService.approve(id, admin, comment));
    }

    // Отклонение (только админ)
    @PostMapping("/admin/teacher/applications/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<TeacherApplicationResponse> reject(
            @PathVariable UUID id,
            @AuthenticationPrincipal User admin,
            @RequestParam(required = false, defaultValue = "") String comment
    ) {
        return ResponseEntity.ok(applicationService.reject(id, admin, comment));
    }
}
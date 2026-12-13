package ru.kpk.authservice.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import ru.kpk.authservice.model.RoleType;
import ru.kpk.authservice.model.User;
import ru.kpk.authservice.repository.RoleRepository;
import ru.kpk.authservice.repository.UserRepository;

import java.util.UUID;

@RestController
@RequestMapping("/admin/users")
public class AdminUserController {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final ru.kpk.authservice.audit.AuditLog audit;

    public AdminUserController(UserRepository userRepository, RoleRepository roleRepository, ru.kpk.authservice.audit.AuditLog audit) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.audit = audit;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public java.util.List<ru.kpk.authservice.dto.UserProfileResponse> list() {
        return userRepository.findAll().stream().map(user -> new ru.kpk.authservice.dto.UserProfileResponse(
                user.getId().toString(), user.getEmail(), user.getRole().getCode(), user.getStatus())).toList();
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<Void> status(@PathVariable UUID id,
                                      @RequestParam ru.kpk.authservice.model.UserStatus status,
                                      @org.springframework.security.core.annotation.AuthenticationPrincipal User admin) {
        if (id.equals(admin.getId())) return ResponseEntity.badRequest().build();
        var user = userRepository.findById(id).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND));
        user.setStatus(status);
        user.invalidateTokens();
        userRepository.save(user);
        audit.add(admin.getId(), id.toString(), "USER_STATUS", status.name());
        return ResponseEntity.noContent().build();
    }

    // Смена роли админом
    @PutMapping("/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    @org.springframework.transaction.annotation.Transactional
    public ResponseEntity<String> changeRole(
            @PathVariable UUID id,
            @RequestParam RoleType newRole,
            @org.springframework.security.core.annotation.AuthenticationPrincipal User admin
    ) {
        if (id.equals(admin.getId()) && newRole != RoleType.ADMIN) return ResponseEntity.badRequest().build();
        User user = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Пользователь не найден"));

        user.setRole(roleRepository.findByCode(newRole)
                .orElseThrow(() -> new RuntimeException("Роль не найдена")));
        userRepository.save(user);

        audit.add(admin.getId(), id.toString(), "USER_ROLE", newRole.name());
        return ResponseEntity.ok("Роль изменена на " + newRole);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/{id}/name")
    public ResponseEntity<String> getUserName(@PathVariable UUID id) {
        return userRepository.findById(id)
                .map(user -> ResponseEntity.ok(user.getEmail()))
                .orElse(ResponseEntity.notFound().build());
    }
}
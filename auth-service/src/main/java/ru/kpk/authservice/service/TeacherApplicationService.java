package ru.kpk.authservice.service;

import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;
import ru.kpk.authservice.dto.TeacherApplicationRequest;
import ru.kpk.authservice.dto.TeacherApplicationResponse;
import ru.kpk.authservice.model.*;
import ru.kpk.authservice.repository.RoleRepository;
import ru.kpk.authservice.repository.TeacherApplicationRepository;
import ru.kpk.authservice.repository.UserRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class TeacherApplicationService {

    private final TeacherApplicationRepository applicationRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    @org.springframework.beans.factory.annotation.Autowired
    private ru.kpk.authservice.audit.AuditLog audit;

    public TeacherApplicationService(TeacherApplicationRepository applicationRepository,
                                     UserRepository userRepository, RoleRepository roleRepository) {
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
    }

    // Подача заявки пользователем
    public TeacherApplicationResponse createApplication(User user, TeacherApplicationRequest request) {
        if (user.getRole().getCode() == RoleType.TEACHER) {
            throw new IllegalArgumentException("Вы уже являетесь преподавателем");
        }
        if (user.getRole().getCode() != RoleType.USER) {
            throw new IllegalArgumentException("Заявку может подать слушатель");
        }
        if (request.getQualification() == null || request.getQualification().isBlank()) {
            throw new IllegalArgumentException("Опишите квалификацию");
        }

        boolean hasPending = applicationRepository.findAllByUserId(user.getId()).stream()
                .anyMatch(app -> app.getStatus() == ApplicationStatus.PENDING);
        if (hasPending) {
            throw new IllegalArgumentException("У вас уже есть заявка на рассмотрении");
        }

        if (request.getWorks() == null || request.getWorks().isEmpty()
                || request.getWorks().stream().anyMatch(link -> link == null || link.isBlank() || link.length() > 255)) {
            throw new IllegalArgumentException("Нужно приложить хотя бы одну работу");
        }

        TeacherApplication app = new TeacherApplication();
        app.setUser(user);
        app.setQualification(request.getQualification());
        app.setWorks(request.getWorks());
        app.setStatus(ApplicationStatus.PENDING);
        applicationRepository.save(app);

        return toResponse(app);
    }

    // Список заявок и их статусов для пользователя
    public List<TeacherApplicationResponse> getApplicationsByUser(User user) {
        return applicationRepository.findAllByUserId(user.getId()).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    // Список заявок для админа
    public List<TeacherApplicationResponse> getAllApplications() {
        return applicationRepository.findAll().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    // Одобрение заявки
    @Transactional
    public TeacherApplicationResponse approve(UUID applicationId, User admin, String comment) {
        TeacherApplication app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new RuntimeException("Заявка не найдена"));

        if (app.getStatus() != ApplicationStatus.PENDING) {
            throw new IllegalArgumentException("Заявка уже рассмотрена");
        }

        Role teacherRole = roleRepository.findByCode(RoleType.TEACHER)
                .orElseGet(() -> roleRepository.save(
                        new Role(RoleType.TEACHER, "Преподаватель", List.of("CREATE_COURSES"))));

        // Меняем роль пользователя на TEACHER
        User applicant = app.getUser();
        applicant.setRole(teacherRole);
        userRepository.save(applicant);

        app.setStatus(ApplicationStatus.APPROVED);
        if (audit != null) {
            audit.add(admin.getId(), applicant.getId().toString(), "USER_ROLE", "TEACHER");
            audit.add(admin.getId(), applicationId.toString(), "TEACHER_APPLICATION", "APPROVED");
        }
        app.setReviewerId(admin.getId());
        app.setDecisionAt(LocalDateTime.now());
        app.setComment(comment);
        applicationRepository.save(app);

        return toResponse(app);
    }

    // Отклонение заявки
    @Transactional
    public TeacherApplicationResponse reject(UUID applicationId, User admin, String comment) {
        TeacherApplication app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new RuntimeException("Заявка не найдена"));

        if (app.getStatus() != ApplicationStatus.PENDING) {
            throw new IllegalArgumentException("Заявка уже рассмотрена");
        }

        if (comment == null || comment.isBlank()) throw new IllegalArgumentException("Укажите причину отклонения");
        app.setStatus(ApplicationStatus.REJECTED);
        if (audit != null) audit.add(admin.getId(), applicationId.toString(), "TEACHER_APPLICATION", "REJECTED");
        app.setReviewerId(admin.getId());
        app.setDecisionAt(LocalDateTime.now());
        app.setComment(comment);
        applicationRepository.save(app);

        return toResponse(app);
    }



    private TeacherApplicationResponse toResponse(TeacherApplication app) {
        return new TeacherApplicationResponse(
                app.getId(),
                app.getUser().getEmail(),
                app.getQualification(),
                app.getWorks(),
                app.getStatus(),
                app.getDecisionAt(),
                app.getComment()
        );
    }
}
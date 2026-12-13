package ru.kpk.authservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.kpk.authservice.dto.TeacherApplicationRequest;
import ru.kpk.authservice.model.*;
import ru.kpk.authservice.repository.RoleRepository;
import ru.kpk.authservice.repository.TeacherApplicationRepository;
import ru.kpk.authservice.repository.UserRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TeacherApplicationServiceTest {

    @Mock
    private TeacherApplicationRepository applicationRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @InjectMocks
    private TeacherApplicationService applicationService;

    private User user;
    private Role userRole;
    private Role teacherRole;
    private TeacherApplicationRequest request;

    @BeforeEach
    void setUp() {
        userRole = new Role(RoleType.USER, "Слушатель", List.of("READ_COURSES"));
        teacherRole = new Role(RoleType.TEACHER, "Преподаватель", List.of("CREATE_COURSES"));

        user = new User();
        user.setEmail("student@example.com");
        user.setRole(userRole);
        user.setStatus(UserStatus.ACTIVE);

        request = new TeacherApplicationRequest();
        request.setQualification("Опыт 3 года");
        request.setWorks(List.of("https://example.com/work.pdf"));
    }

    // Успешное создание заявки
    @Test
    void createApplication_success() {
        when(applicationRepository.findAllByUserId(any())).thenReturn(new ArrayList<>());
        when(applicationRepository.save(any(TeacherApplication.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = applicationService.createApplication(user, request);

        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.PENDING);
        assertThat(response.getUserEmail()).isEqualTo("student@example.com");
        verify(applicationRepository).save(any(TeacherApplication.class));
    }

    // Пустой список работ
    @Test
    void createApplication_emptyWorks_shouldThrow() {
        request.setWorks(List.of());

        assertThatThrownBy(() -> applicationService.createApplication(user, request))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("хотя бы одну работу");
    }

    // Пользователь уже преподаватель
    @Test
    void createApplication_alreadyTeacher_shouldThrow() {
        user.setRole(teacherRole);

        assertThatThrownBy(() -> applicationService.createApplication(user, request))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("уже являетесь преподавателем");
    }

    // Уже есть активная заявка на рассмотрении
    @Test
    void createApplication_hasPending_shouldThrow() {
        TeacherApplication pending = new TeacherApplication();
        pending.setStatus(ApplicationStatus.PENDING);
        when(applicationRepository.findAllByUserId(any())).thenReturn(List.of(pending));

        assertThatThrownBy(() -> applicationService.createApplication(user, request))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("уже есть заявка на рассмотрении");
    }

    // Успешное одобрение заявки
    @Test
    void approve_success_changesRoleToTeacher() {
        UUID appId = UUID.randomUUID();
        User admin = new User();
        admin.setEmail("admin@example.com");
        admin.setRole(new Role(RoleType.ADMIN, "Администратор", List.of("ALL")));

        TeacherApplication app = new TeacherApplication();
        app.setUser(user);
        app.setStatus(ApplicationStatus.PENDING);
        app.setWorks(List.of("https://example.com/work.pdf"));

        when(applicationRepository.findById(appId)).thenReturn(Optional.of(app));
        when(roleRepository.findByCode(RoleType.TEACHER)).thenReturn(Optional.of(teacherRole));
        when(applicationRepository.save(any(TeacherApplication.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = applicationService.approve(appId, admin, "Одобрено");

        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.APPROVED);
        assertThat(user.getRole().getCode()).isEqualTo(RoleType.TEACHER);
        verify(userRepository).save(user);
    }

    // Заявка уже была рассмотрена
    @Test
    void approve_alreadyProcessed_shouldThrow() {
        UUID appId = UUID.randomUUID();
        TeacherApplication app = new TeacherApplication();
        app.setStatus(ApplicationStatus.APPROVED);
        when(applicationRepository.findById(appId)).thenReturn(Optional.of(app));

        assertThatThrownBy(() -> applicationService.approve(appId, user, ""))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("уже рассмотрена");
    }

    // Успешное отклонение заявки
    @Test
    void reject_success() {
        UUID appId = UUID.randomUUID();
        User admin = new User();
        admin.setRole(new Role(RoleType.ADMIN, "Администратор", List.of("ALL")));

        TeacherApplication app = new TeacherApplication();
        app.setUser(user);
        app.setStatus(ApplicationStatus.PENDING);
        app.setWorks(List.of("https://example.com/work.pdf"));

        when(applicationRepository.findById(appId)).thenReturn(Optional.of(app));
        when(applicationRepository.save(any(TeacherApplication.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        var response = applicationService.reject(appId, admin, "Недостаточно опыта");

        assertThat(response.getStatus()).isEqualTo(ApplicationStatus.REJECTED);
        assertThat(response.getComment()).isEqualTo("Недостаточно опыта");
    }
}

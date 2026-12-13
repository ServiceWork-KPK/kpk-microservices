package ru.kpk.authservice.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.kpk.authservice.dto.RegisterRequest;
import ru.kpk.authservice.model.Role;
import ru.kpk.authservice.model.RoleType;
import ru.kpk.authservice.model.User;
import ru.kpk.authservice.repository.RoleRepository;
import ru.kpk.authservice.repository.UserRepository;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class AuthControllerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthController authController;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    // Успешная регистрация
    void register_ValidRequest_ReturnsOk() {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("test@example.com");
        request.setPassword("password123");

        when(userRepository.existsByEmail("test@example.com")).thenReturn(false);
        when(roleRepository.findByCode(RoleType.USER)).thenReturn(Optional.of(new Role(RoleType.USER, "Слушатель", null)));
        when(passwordEncoder.encode("password123")).thenReturn("hashed_password");
        when(userRepository.save(any(User.class))).thenReturn(new User());

        ResponseEntity<String> response = authController.register(request);

        assertEquals(200, response.getStatusCode().value());
        assertEquals("Пользователь успешно зарегестрирован.", response.getBody());
        verify(userRepository, times(1)).save(any(User.class));
    }

    // Email уже занят
    @Test
    void register_EmailAlreadyExists_ReturnsBadRequest() {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("existing@example.com");
        request.setPassword("password123");

        when(userRepository.existsByEmail("existing@example.com")).thenReturn(true);

        ResponseEntity<String> response = authController.register(request);

        assertEquals(400, response.getStatusCode().value());
        assertTrue(response.getBody().contains("уже существует"));
        verify(userRepository, never()).save(any(User.class));
    }

    // Пустой email
    @Test
    void register_EmptyEmail_ReturnsBadRequest() {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("");
        request.setPassword("password123");

        ResponseEntity<String> response = authController.register(request);

        assertEquals(400, response.getStatusCode().value());
        assertTrue(response.getBody().contains("email не может быть пустым"));
        verify(userRepository, never()).save(any(User.class));
    }

    // NULL email
    void register_NullEmail_ReturnsBadRequest() {
        RegisterRequest request = new RegisterRequest();
        request.setEmail(null);
        request.setPassword("password123");

        ResponseEntity<String> response = authController.register(request);

        assertEquals(400, response.getStatusCode().value());
        assertTrue(response.getBody().contains("email не может быть пустым"));
    }

    // Пустой пароль
    @Test
    void register_EmptyPassword_ReturnsBadRequest() {
        RegisterRequest request = new RegisterRequest();
        request.setEmail("test@example.com");
        request.setPassword("");

        ResponseEntity<String> response = authController.register(request);

        assertEquals(400, response.getStatusCode().value());
        assertTrue(response.getBody().contains("пароль не может быть пустым"));
    }
}

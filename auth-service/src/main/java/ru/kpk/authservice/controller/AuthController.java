package ru.kpk.authservice.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.kpk.authservice.config.JwtService;
import ru.kpk.authservice.dto.AuthResponse;
import ru.kpk.authservice.dto.LoginRequest;
import ru.kpk.authservice.dto.RegisterRequest;
import ru.kpk.authservice.model.Role;
import ru.kpk.authservice.model.RoleType;
import ru.kpk.authservice.model.User;
import ru.kpk.authservice.model.UserStatus;
import ru.kpk.authservice.service.Accounts;
import ru.kpk.authservice.repository.RoleRepository;
import ru.kpk.authservice.repository.UserRepository;

@RestController
@RequestMapping("/auth")
public class AuthController {
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;

    public AuthController(UserRepository userRepository, RoleRepository roleRepository,
                          PasswordEncoder passwordEncoder, JwtService jwtService,
                          AuthenticationManager authenticationManager) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
    }

    @PostMapping("/register")
    public ResponseEntity<String> register(@RequestBody RegisterRequest request) {
        var email = Accounts.normalize(request.getEmail());
        if (email.isEmpty()) {
            return ResponseEntity.badRequest().body("Ошибка: email не может быть пустым.");
        }
        if (request.getPassword() == null || request.getPassword().isEmpty()) {
            return ResponseEntity.badRequest().body("Ошибка: пароль не может быть пустым.");
        }
        if (!Accounts.validEmail(email) || !Accounts.validPassword(request.getPassword())) {
            return ResponseEntity.badRequest().body("Проверьте email и пароль (не менее 8 символов и не более 72 байт).");
        }
        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.badRequest().body("Ошибка: пользователь с таким email уже существует.");
        }

        Role userRole = roleRepository.findByCode(RoleType.USER).
                orElseGet(()-> roleRepository.save(new Role(RoleType.USER,
                        "Слушатель", java.util.List.of("READ_COURSES"))));

        User newUser = new User();
        newUser.setEmail(email);
        newUser.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        newUser.setRole(userRole);
        newUser.setStatus(UserStatus.ACTIVE);

        userRepository.save(newUser);
        return ResponseEntity.ok("Пользователь успешно зарегестрирован.");
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        Accounts.normalize(request.getEmail()),
                        request.getPassword()
                )
        );

        User user = userRepository.findByEmail(Accounts.normalize(request.getEmail()))
                .orElseThrow(() -> new RuntimeException("Пользователь не найден"));

        String token = jwtService.generateToken(user);
        return ResponseEntity.ok(new AuthResponse(token));
    }
}

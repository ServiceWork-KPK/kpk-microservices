package ru.kpk.authservice.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import ru.kpk.authservice.dto.UpdateProfileRequest;
import ru.kpk.authservice.dto.UserProfileResponse;
import ru.kpk.authservice.model.User;
import ru.kpk.authservice.repository.UserRepository;

@RestController
@RequestMapping("/me")
public class UserController {
    private final UserRepository userRepository;

    public UserController (UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping
    public ResponseEntity<UserProfileResponse> getProfile(@AuthenticationPrincipal User user) {
        UserProfileResponse response = new UserProfileResponse(
                user.getId().toString(),
                user.getEmail(),
                user.getRole().getCode(),
                user.getStatus(), user.getDisplayName()
        );
        return ResponseEntity.ok(response);
    }

    @PutMapping
    public ResponseEntity<?> updateProfile(
            @AuthenticationPrincipal User user,
            @RequestBody UpdateProfileRequest request
    ) {
        String email = request.getEmail() == null ? user.getEmail()
                : ru.kpk.authservice.service.Accounts.normalize(request.getEmail());
        String display = request.getDisplayName();
        if (display != null && display.strip().length() > 150) {
            return ResponseEntity.badRequest().body("Имя должно содержать до 150 символов");
        }
        if (!ru.kpk.authservice.service.Accounts.validEmail(email)) {
            return ResponseEntity.badRequest().body("Проверьте email");
        }
        if (!email.equals(user.getEmail())) {

            // Проверка на занятость
            if (userRepository.existsByEmail(email)) {
                return ResponseEntity.badRequest().body("Email уже используется");
            }
            user.setEmail(email);
            user.invalidateTokens();
        }
        if (display != null) user.setDisplayName(display.isBlank() ? null : display.strip());
        userRepository.save(user);

        return ResponseEntity.ok(toResponse(user));
    }

    private UserProfileResponse toResponse(User user) {
        return new UserProfileResponse(
                user.getId().toString(),
                user.getEmail(),
                user.getRole().getCode(),
                user.getStatus(), user.getDisplayName()
        );
    }
}

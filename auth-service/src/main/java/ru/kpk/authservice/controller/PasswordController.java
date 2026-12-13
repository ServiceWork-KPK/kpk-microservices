package ru.kpk.authservice.controller;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.kpk.authservice.service.PasswordRecovery;

@RestController
@RequestMapping("/auth")
public class PasswordController {
    private final PasswordRecovery recovery;

    public PasswordController(PasswordRecovery recovery) { this.recovery = recovery; }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgot(@RequestBody Email request) { recovery.request(request.email()); }

    @PostMapping("/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reset(@RequestBody Reset request) { recovery.confirm(request.token(), request.newPassword()); }

    public record Email(String email) {}
    public record Reset(String token, String newPassword) {}
}

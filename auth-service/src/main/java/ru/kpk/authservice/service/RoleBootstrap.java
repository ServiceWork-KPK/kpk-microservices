package ru.kpk.authservice.service;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.kpk.authservice.model.*;
import ru.kpk.authservice.repository.*;

@Component
public class RoleBootstrap implements ApplicationRunner {
    private final RoleRepository roles;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final String email;
    private final String password;

    public RoleBootstrap(RoleRepository roles, UserRepository users, PasswordEncoder encoder,
                         @Value("${ADMIN_EMAIL:}") String email, @Value("${ADMIN_PASSWORD:}") String password) {
        this.roles = roles;
        this.users = users;
        this.encoder = encoder;
        this.email = Accounts.normalize(email);
        this.password = password;
    }

    @Override @Transactional
    public void run(ApplicationArguments arguments) {
        var names = Map.of(RoleType.USER, "Слушатель", RoleType.TEACHER, "Преподаватель", RoleType.ADMIN, "Администратор");
        var permissions = Map.of(RoleType.USER, List.of("READ_COURSES", "ENROLL"),
                RoleType.TEACHER, List.of("READ_COURSES", "CREATE_COURSES", "GRADE"),
                RoleType.ADMIN, List.of("MANAGE_USERS", "MODERATE_COURSES", "REVIEW_PAYMENTS", "READ_REPORTS"));
        for (var code : RoleType.values()) {
            if (roles.findByCode(code).isEmpty()) roles.save(new Role(code, names.get(code), permissions.get(code)));
        }
        if (!email.isBlank() && !users.existsByEmail(email)) {
            if (!Accounts.validEmail(email) || !Accounts.validPassword(password)) {
                throw new IllegalArgumentException("Проверьте ADMIN_EMAIL и ADMIN_PASSWORD");
            }
            users.save(new User(email, encoder.encode(password), roles.findByCode(RoleType.ADMIN).orElseThrow(), UserStatus.ACTIVE));
        }
    }
}

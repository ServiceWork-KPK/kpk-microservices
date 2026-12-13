package ru.kpk.authservice;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.password.PasswordEncoder;
import ru.kpk.authservice.model.Role;
import ru.kpk.authservice.model.RoleType;
import ru.kpk.authservice.model.User;
import ru.kpk.authservice.model.UserStatus;
import ru.kpk.authservice.repository.RoleRepository;
import ru.kpk.authservice.repository.UserRepository;

import java.util.List;

@SpringBootApplication
public class AuthServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(AuthServiceApplication.class, args);
	}

	@Bean
    CommandLineRunner initAdmin(RoleRepository roleRepository, UserRepository userRepository, PasswordEncoder encoder) {
		return args -> {
			if (!userRepository.existsByEmail("admin@example.com")) {
				Role adminRole = roleRepository.findByCode(RoleType.ADMIN)
						.orElseGet(() -> roleRepository.save(new Role(RoleType.ADMIN, "Администратор", List.of("ALL"))));
				User admin = new User();
				admin.setEmail("admin@example.com");
				admin.setPasswordHash(encoder.encode("admin123"));
				admin.setRole(adminRole);
				admin.setStatus(UserStatus.ACTIVE);
				userRepository.save(admin);
			}
		};
	}
}

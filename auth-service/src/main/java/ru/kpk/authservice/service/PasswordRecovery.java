package ru.kpk.authservice.service;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import ru.kpk.authservice.model.PasswordReset;
import ru.kpk.authservice.repository.*;

@Service
public class PasswordRecovery {
    private final UserRepository users;
    private final PasswordResetRepository resets;
    private final PasswordEncoder encoder;
    private final ObjectProvider<JavaMailSender> mail;
    private final String sender;
    private final String host;
    private final SecureRandom random = new SecureRandom();

    public PasswordRecovery(UserRepository users, PasswordResetRepository resets, PasswordEncoder encoder,
                            ObjectProvider<JavaMailSender> mail, @Value("${MAIL_FROM:no-reply@example.com}") String sender,
                            @Value("${spring.mail.host:}") String host) {
        this.users = users;
        this.resets = resets;
        this.encoder = encoder;
        this.mail = mail;
        this.sender = sender;
        this.host = host;
    }

    @Transactional
    public void request(String email) {
        JavaMailSender client = mail.getIfAvailable();
        if (client == null || host.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "SMTP не настроен");
        var user = users.findByEmail(Accounts.normalize(email)).orElse(null);
        if (user == null || !user.isEnabled()) return;
        var now = Instant.now();
        var last = resets.findFirstByUserIdOrderByCreatedAtDesc(user.getId());
        if (last.isPresent() && last.get().createdAt.plusSeconds(60).isAfter(now)) return;
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        resets.deleteByUserId(user.getId());
        var reset = new PasswordReset();
        reset.hash = hash(token);
        reset.userId = user.getId();
        reset.createdAt = now;
        reset.expiresAt = now.plus(Duration.ofMinutes(30));
        resets.save(reset);
        var message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(user.getEmail());
        message.setSubject("Восстановление пароля КПК");
        message.setText("Код восстановления действует 30 минут.\n\n" + token);
        try {
            client.send(message);
        } catch (org.springframework.mail.MailException ex) {
            org.slf4j.LoggerFactory.getLogger(getClass()).warn("SMTP не принял сообщение восстановления пароля");
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Сервис доставки почты недоступен");
        }
    }

    @Transactional
    public void confirm(String token, String password) {
        if (token == null || token.length() != 43 || !Accounts.validPassword(password)) {
            throw new IllegalArgumentException("Проверьте код восстановления и новый пароль");
        }
        var reset = resets.lock(hash(token)).orElseThrow(this::invalid);
        if (!reset.expiresAt.isAfter(Instant.now())) throw invalid();
        var user = users.findById(reset.userId).filter(u -> u.isEnabled()).orElseThrow(this::invalid);
        user.setPasswordHash(encoder.encode(password));
        user.invalidateTokens();
        users.save(user);
        resets.delete(reset);
    }

    private IllegalArgumentException invalid() {
        return new IllegalArgumentException("Код недействителен или просрочен");
    }

    private String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}

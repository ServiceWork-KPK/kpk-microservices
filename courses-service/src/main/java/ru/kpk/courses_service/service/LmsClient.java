package ru.kpk.courses_service.service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import ru.kpk.courses_service.config.ServiceAccess;
import ru.kpk.courses_service.model.Enrollment;
import tools.jackson.databind.ObjectMapper;

@Component
public class LmsClient {
    private final String baseUrl;
    private final String apiKey;
    private final String signingKey;
    private final ObjectMapper json;

    public LmsClient(@Value("${LMS_URL:}") String baseUrl, @Value("${LMS_API_KEY:}") String apiKey,
                     @Value("${LMS_RESPONSE_SECRET:}") String signingKey, ObjectMapper json) {
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.signingKey = signingKey;
        this.json = json;
        if (!baseUrl.isBlank() && (!"https".equalsIgnoreCase(URI.create(baseUrl).getScheme())
                || apiKey.isBlank() || signingKey.isBlank())) {
            throw new IllegalStateException("Для LMS требуются HTTPS, API key и секрет подписи");
        }
    }

    public Snapshot fetch(Enrollment enrollment) {
        if (baseUrl.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "LMS не настроена");
        try {
            var response = ServiceAccess.client(baseUrl).get()
                    .uri(b -> b.path("/progress").queryParam("enrollmentId", enrollment.getId())
                            .queryParam("userId", enrollment.getUserId())
                            .queryParam("courseId", enrollment.getCourse().getId()).build())
                    .headers(headers -> headers.setBearerAuth(apiKey)).retrieve().toEntity(byte[].class);
            var body = response.getBody();
            var signature = response.getHeaders().getFirst("X-LMS-Signature");
            if (body == null || signature == null || !signed(body, signature)) {
                throw new IllegalArgumentException("Invalid LMS signature");
            }
            var result = json.readValue(body, Snapshot.class);
            if (!enrollment.getId().equals(result.enrollmentId()) || !enrollment.getUserId().equals(result.userId())
                    || !enrollment.getCourse().getId().equals(result.courseId())) {
                throw new IllegalArgumentException("Invalid LMS enrollment");
            }
            return result;
        } catch (RuntimeException | GeneralSecurityException ex) {
            org.slf4j.LoggerFactory.getLogger("integration.lms")
                    .warn("Не удалось получить подтверждённый результат LMS, тип ошибки {}", ex.getClass().getSimpleName());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Не удалось получить прогресс из LMS");
        }
    }

    private boolean signed(byte[] body, String signature) throws GeneralSecurityException {
        var mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(signingKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return MessageDigest.isEqual(mac.doFinal(body), HexFormat.of().parseHex(signature));
    }

    public record Snapshot(UUID enrollmentId, UUID userId, UUID courseId, List<UUID> completedLessonIds,
                           UUID testId, Integer score, java.time.Instant updatedAt) {}
}

package ru.kpk.courses_service.patterns.facade;

import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import ru.kpk.courses_service.config.ServiceAccess;
import ru.kpk.courses_service.model.Enrollment;

@Component
public class PaymentSystem {
    private final RestClient payments;
    private final String secret;

    public PaymentSystem(@Value("${app.payment-service.url}") String url,
                         @Value("${app.internal-secret}") String secret) {
        this.payments = ServiceAccess.client(url);
        this.secret = secret;
    }

    public Checkout processPayment(Enrollment enrollment) {
        var price = enrollment.getAgreedPrice() == null ? enrollment.getCourse().getPrice() : enrollment.getAgreedPrice();
        try {
            return payments.post().uri("/payments/create").header("X-Internal-Secret", secret)
                    .body(Map.of("enrollmentId", enrollment.getId(), "userId", enrollment.getUserId(),
                            "courseId", enrollment.getCourse().getId(), "amount", price))
                    .retrieve().body(Checkout.class);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Не удалось создать платёж. Повторите запрос записи");
        }
    }

    public record Checkout(UUID id, String paymentUrl, String status) {}
}

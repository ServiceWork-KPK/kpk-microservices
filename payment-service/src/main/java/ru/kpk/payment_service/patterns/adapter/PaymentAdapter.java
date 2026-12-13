package ru.kpk.payment_service.patterns.adapter;

import java.math.BigDecimal;
import java.net.URI;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import ru.kpk.payment_service.config.ServiceAccess;

@Component
public class PaymentAdapter implements PaymentProcessor {
    private final String baseUrl;
    private final String publicUrl;
    private final String apiKey;
    private final ExternalPaymentProvider signature;

    public PaymentAdapter(@Value("${PROVIDER_URL:}") String baseUrl,
                          @Value("${PAYMENT_PUBLIC_URL:http://localhost:8082}") String publicUrl,
                          @Value("${PROVIDER_API_KEY:}") String apiKey,
                          @Value("${PROVIDER_CALLBACK_SECRET:}") String secret) {
        this.baseUrl = baseUrl;
        this.publicUrl = publicUrl;
        this.apiKey = apiKey;
        this.signature = new ExternalPaymentProvider(secret);
        if (!sandbox() && (!"https".equalsIgnoreCase(URI.create(baseUrl).getScheme())
                || apiKey.isBlank() || secret.isBlank())) {
            throw new IllegalStateException("Для провайдера требуются HTTPS, API key и секрет callback");
        }
    }

    @Override public Checkout create(UUID id, BigDecimal amount) {
        if (sandbox()) return new Checkout(id.toString(), publicUrl + "/payments/" + id + "/sandbox");
        var checkout = ServiceAccess.client(baseUrl).post().uri("/payments")
                .headers(headers -> headers.setBearerAuth(apiKey)).header("Idempotency-Key", id.toString())
                .body(Map.of("orderId", id, "amount", amount, "currency", "RUB",
                        "callbackUrl", publicUrl + "/payments/provider/callback"))
                .retrieve().body(Checkout.class);
        if (checkout == null || checkout.reference() == null || checkout.url() == null
                || !"https".equalsIgnoreCase(URI.create(checkout.url()).getScheme())) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Некорректный ответ платёжного провайдера");
        }
        return checkout;
    }

    @Override public ProviderStatus status(String reference) {
        return ServiceAccess.client(baseUrl).get().uri("/payments/{ref}", reference)
                .headers(headers -> headers.setBearerAuth(apiKey)).retrieve().body(ProviderStatus.class);
    }

    @Override public String refund(String reference, UUID id, BigDecimal amount) {
        if (sandbox()) return id.toString();
        var result = ServiceAccess.client(baseUrl).post().uri("/payments/{ref}/refunds", reference)
                .headers(headers -> headers.setBearerAuth(apiKey)).header("Idempotency-Key", "refund-" + id)
                .body(Map.of("amount", amount, "currency", "RUB")).retrieve().body(RefundConfirmation.class);
        if (result == null || !"REFUNDED".equals(result.state()) || result.reference() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Провайдер ещё не подтвердил возврат");
        }
        return result.reference();
    }

    @Override public boolean authentic(UUID id, String value) { return signature.verify(id, value); }
    @Override public boolean sandbox() { return baseUrl.isBlank(); }

    public record RefundConfirmation(String reference, String state) {}
}

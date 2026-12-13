package ru.kpk.courses_service.config;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ServiceAccess {
    private final RestClient auth;
    private final String secret;

    public ServiceAccess(@Value("${app.auth-service.url}") String authUrl,
                         @Value("${app.internal-secret}") String secret) {
        this.auth = client(authUrl);
        this.secret = secret;
    }

    public static RestClient client(String url) {
        var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        var factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(5));
        return RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }

    public Actor authenticate(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        try {
            var actor = auth.get().uri("/me").header("Authorization", authorization)
                    .retrieve().body(Actor.class);
            if (actor == null || actor.id() == null || !"ACTIVE".equals(actor.status())) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
            }
            return actor;
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 401 || ex.getStatusCode().value() == 403) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Auth Service недоступен");
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Auth Service недоступен");
        }
    }

    public void internal(String provided) {
        if (secret.isBlank() || provided == null || !MessageDigest.isEqual(
                secret.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }

    public record Actor(UUID id, String email, String role, String status, String displayName) {
        public void require(String... roles) {
            for (String allowed : roles) {
                if (allowed.equals(role)) return;
            }
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }
}

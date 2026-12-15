package ma.kochini.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

/**
 * Boots the real gateway. Routes point at a closed port, so a request that passes security fails upstream (5xx);
 * a request stopped by security gets 401 or 403 without leaving the gateway.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "IDENTITY_URL=http://127.0.0.1:1", "TRAINING_URL=http://127.0.0.1:1",
        "NUTRITION_URL=http://127.0.0.1:1", "COACHING_URL=http://127.0.0.1:1",
        "CORS_ALLOWED_ORIGINS=http://localhost:8080"})
class GatewaySecurityTest {

    @Value("${local.server.port}")
    int port;

    @MockitoBean
    ReactiveJwtDecoder decoder;

    WebTestClient client;

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
        when(decoder.decode(anyString())).thenReturn(Mono.error(new BadJwtException("bad")));
        when(decoder.decode("good")).thenReturn(Mono.just(Jwt.withTokenValue("good").header("alg", "RS256")
                .subject("00000000-0000-4000-8000-000000000001").claim("role", "user")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build()));
    }

    @Test
    void apiCallsWithoutTokenAreRejectedAtTheGateway() {
        client.get().uri("/api/foods?q=rice").exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/workouts").header(HttpHeaders.AUTHORIZATION, "Bearer forged").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void validTokenIsForwarded() {
        HttpStatus status = (HttpStatus) client.get().uri("/api/foods?q=rice").header(HttpHeaders.AUTHORIZATION, "Bearer good")
                .exchange().returnResult(String.class).getStatus();
        assertThat(status.is5xxServerError()).as("passed security, upstream is down").isTrue();
    }

    @Test
    void loginIsPublic() {
        HttpStatus status = (HttpStatus) client.post().uri("/api/auth/login").bodyValue("{}")
                .header(HttpHeaders.CONTENT_TYPE, "application/json").exchange().returnResult(String.class).getStatus();
        assertThat(status.is5xxServerError()).isTrue();
    }

    @Test
    void anythingOutsideApiIsDenied() {
        client.get().uri("/.well-known/jwks.json").exchange().expectStatus().value(s -> assertThat(s).isIn(401, 403));
        client.get().uri("/actuator/env").exchange().expectStatus().value(s -> assertThat(s).isIn(401, 403, 404));
    }

    @Test
    void corsPreflightOnlyForTheWebClientOrigin() {
        client.options().uri("/api/foods").header(HttpHeaders.ORIGIN, "http://localhost:8080")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization")
                .exchange().expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:8080");
        client.options().uri("/api/foods").header(HttpHeaders.ORIGIN, "https://evil.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange().expectStatus().isForbidden();
    }

    @Test
    void healthIsPublic() {
        client.get().uri("/actuator/health").exchange().expectStatus().isOk();
    }
}

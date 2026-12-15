package ma.kochini.identity.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import ma.kochini.common.security.JwtClaims;
import ma.kochini.common.security.TokenValidators;
import ma.kochini.identity.config.JwtProperties;
import ma.kochini.identity.config.RsaKeys;
import ma.kochini.identity.user.Role;
import ma.kochini.identity.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class TokenServiceTest {

    private final KeyPair keys = RsaKeys.generate();
    private final RSAKey jwk = new RSAKey.Builder((RSAPublicKey) keys.getPublic())
            .privateKey((RSAPrivateKey) keys.getPrivate()).keyID("test").build();
    private final JwtProperties props = new JwtProperties(null, "test", Duration.ofMinutes(15), Duration.ofDays(30));

    private TokenService service(Instant now) {
        return new TokenService(new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(jwk))), props,
                Clock.fixed(now, ZoneOffset.UTC));
    }

    private NimbusJwtDecoder decoder() {
        NimbusJwtDecoder d = NimbusJwtDecoder.withPublicKey((RSAPublicKey) keys.getPublic()).build();
        d.setJwtValidator(TokenValidators.kochini());
        return d;
    }

    private static User coach() {
        return new User(UUID.randomUUID(), "youssef@example.com", "x", "Youssef Amrani", Role.COACH, Instant.now());
    }

    @Test
    void accessTokenCarriesIdentityRoleAndPassesValidation() {
        User u = coach();
        Jwt jwt = decoder().decode(service(Instant.now()).accessToken(u));

        assertThat(jwt.getSubject()).isEqualTo(u.getId().toString());
        assertThat(jwt.getClaimAsString(JwtClaims.ROLE)).isEqualTo("coach");
        assertThat(jwt.getClaimAsString(JwtClaims.EMAIL)).isEqualTo("youssef@example.com");
        assertThat(jwt.getAudience()).containsExactly(JwtClaims.AUDIENCE);
        assertThat(jwt.getHeaders()).containsEntry("kid", "test");
        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt())).isEqualTo(Duration.ofMinutes(15));
    }

    @Test
    void expiredTokenIsRejected() {
        String token = service(Instant.now().minus(Duration.ofHours(1))).accessToken(coach());
        assertThatThrownBy(() -> decoder().decode(token)).isInstanceOf(JwtValidationException.class);
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        KeyPair other = RsaKeys.generate();
        NimbusJwtDecoder foreign = NimbusJwtDecoder.withPublicKey((RSAPublicKey) other.getPublic()).build();
        String token = service(Instant.now()).accessToken(coach());
        assertThatThrownBy(() -> foreign.decode(token)).hasMessageContaining("signature");
    }

    @Test
    void refreshTokensAreRandomAndOnlyTheirHashIsStable() {
        TokenService s = service(Instant.now());
        String a = s.newRefreshToken();
        String b = s.newRefreshToken();
        assertThat(a).isNotEqualTo(b).hasSizeGreaterThanOrEqualTo(43);
        assertThat(TokenService.hash(a)).hasSize(64).isEqualTo(TokenService.hash(a)).isNotEqualTo(a);
    }
}

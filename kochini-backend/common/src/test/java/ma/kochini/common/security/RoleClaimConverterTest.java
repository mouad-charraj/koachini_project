package ma.kochini.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class RoleClaimConverterTest {

    private final RoleClaimConverter converter = new RoleClaimConverter();

    private static Jwt jwt(String role) {
        Jwt.Builder b = Jwt.withTokenValue("t").header("alg", "RS256")
                .subject(UUID.randomUUID().toString())
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60));
        if (role != null) b.claim(JwtClaims.ROLE, role);
        return b.build();
    }

    @Test
    void mapsRoleClaimToSpringAuthority() {
        assertThat(converter.convert(jwt("coach"))).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_COACH");
    }

    @Test
    void noRoleMeansNoAuthority() {
        assertThat(converter.convert(jwt(null))).isEmpty();
        assertThat(converter.convert(jwt(" "))).isEmpty();
    }

    @Test
    void currentUserReadsStandardClaims() {
        UUID id = UUID.randomUUID();
        Jwt token = Jwt.withTokenValue("t").header("alg", "RS256").subject(id.toString())
                .claim(JwtClaims.ROLE, "admin").claim(JwtClaims.EMAIL, "a@b.c").claim(JwtClaims.NAME, "Ops").build();
        CurrentUser u = CurrentUser.from(token);
        assertThat(u.id()).isEqualTo(id);
        assertThat(u.isAdmin()).isTrue();
        assertThat(u.isCoach()).isFalse();
        assertThat(u.name()).isEqualTo("Ops");
    }
}

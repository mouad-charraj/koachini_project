package ma.kochini.common.security;

import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * The authenticated caller, read from the access token issued by identity-service.
 * Inject it in a controller with {@code @AuthenticationPrincipal Jwt jwt} and {@link #from(Jwt)}.
 */
public record CurrentUser(UUID id, String email, String name, String role) {

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(
                UUID.fromString(jwt.getSubject()),
                jwt.getClaimAsString(JwtClaims.EMAIL),
                jwt.getClaimAsString(JwtClaims.NAME),
                jwt.getClaimAsString(JwtClaims.ROLE));
    }

    public boolean isAdmin() {
        return "admin".equals(role);
    }

    public boolean isCoach() {
        return "coach".equals(role);
    }
}

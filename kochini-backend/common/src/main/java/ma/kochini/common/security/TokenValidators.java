package ma.kochini.common.security;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;

/** Checks shared by every token consumer: signature time window, issuer and audience. */
public final class TokenValidators {
    private TokenValidators() {}

    public static OAuth2TokenValidator<Jwt> kochini() {
        return new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(JwtClaims.ISSUER),
                new JwtClaimValidator<java.util.List<String>>("aud",
                        aud -> aud != null && aud.contains(JwtClaims.AUDIENCE)));
    }
}

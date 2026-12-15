package ma.kochini.common.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/**
 * Token decoder for services other than identity-service: public keys come from identity-service's JWKS endpoint
 * (fetched lazily, cached, re-fetched when a new key id shows up, so key rotation needs no redeploy).
 * identity-service does not set {@code kochini.security.jwks-uri}; it verifies with its own key instead.
 */
@Configuration
@ConditionalOnProperty("kochini.security.jwks-uri")
public class JwksDecoderConfig {

    @Bean
    JwtDecoder jwtDecoder(@Value("${kochini.security.jwks-uri}") String jwksUri) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(jwksUri).jwsAlgorithm(SignatureAlgorithm.RS256).build();
        decoder.setJwtValidator(TokenValidators.kochini());
        return decoder;
    }
}

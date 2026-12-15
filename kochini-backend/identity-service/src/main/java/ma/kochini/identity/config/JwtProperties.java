package ma.kochini.identity.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param privateKey   RSA private key, PKCS#8, as PEM or bare base64 (env JWT_PRIVATE_KEY). Empty: a key is generated
 *                     at startup, which is fine for local runs only (tokens die with the container, no replicas).
 * @param keyId        "kid" published in the JWKS, change it when rotating the key
 * @param accessTtl    lifetime of access tokens
 * @param refreshTtl   lifetime of refresh tokens
 */
@ConfigurationProperties("kochini.jwt")
public record JwtProperties(
        String privateKey,
        @DefaultValue("kochini-1") String keyId,
        @DefaultValue("15m") Duration accessTtl,
        @DefaultValue("30d") Duration refreshTtl) {}

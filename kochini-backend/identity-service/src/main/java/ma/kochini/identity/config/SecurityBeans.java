package ma.kochini.identity.config;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import ma.kochini.common.security.TokenValidators;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration
public class SecurityBeans {
    private static final Logger log = LoggerFactory.getLogger(SecurityBeans.class);

    @Bean
    RSAKey signingKey(JwtProperties props) {
        KeyPair pair;
        if (props.privateKey() == null || props.privateKey().isBlank()) {
            log.warn("JWT_PRIVATE_KEY is not set: using a generated key. Tokens will not survive a restart. Do not run like this in production.");
            pair = RsaKeys.generate();
        } else {
            pair = RsaKeys.parsePkcs8(props.privateKey());
        }
        return new RSAKey.Builder((RSAPublicKey) pair.getPublic())
                .privateKey((RSAPrivateKey) pair.getPrivate())
                .keyID(props.keyId())
                .build();
    }

    /** Public part only, served at /.well-known/jwks.json for the gateway and the other services. */
    @Bean
    JWKSet publicJwkSet(RSAKey signingKey) {
        return new JWKSet(signingKey.toPublicJWK());
    }

    @Bean
    JwtEncoder jwtEncoder(RSAKey signingKey) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(signingKey)));
    }

    /** identity-service checks its own tokens with the local public key, no HTTP round trip. */
    @Bean
    JwtDecoder jwtDecoder(RSAKey signingKey) throws Exception {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(signingKey.toRSAPublicKey()).build();
        decoder.setJwtValidator(TokenValidators.kochini());
        return decoder;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder(); // bcrypt, upgradable
    }
}

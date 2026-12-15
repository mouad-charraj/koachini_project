package ma.kochini.common.security;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Every service is a stateless OAuth2 resource server: it trusts only access tokens signed by identity-service
 * (keys from its JWKS endpoint, issuer and audience checked; see application.yml of each service).
 * The gateway checks tokens too, but services never rely on that alone.
 * Role rules live next to the endpoints with {@code @PreAuthorize}.
 */
@Configuration
@EnableMethodSecurity
public class ResourceServerSecurityConfig {

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http,
                                    @Value("${kochini.security.public-paths:}") List<String> publicPaths) throws Exception {
        JwtAuthenticationConverter jwtConverter = new JwtAuthenticationConverter();
        jwtConverter.setJwtGrantedAuthoritiesConverter(new RoleClaimConverter());

        http
            .csrf(csrf -> csrf.disable()) // bearer tokens only, no cookies
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> {
                auth.requestMatchers("/actuator/health/**", "/actuator/info").permitAll();
                if (!publicPaths.isEmpty()) {
                    auth.requestMatchers(publicPaths.toArray(String[]::new)).permitAll();
                }
                auth.anyRequest().authenticated();
            })
            .oauth2ResourceServer(rs -> rs.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtConverter)))
            .httpBasic(b -> b.disable())
            .formLogin(f -> f.disable())
            .headers(Customizer.withDefaults());
        return http.build();
    }
}

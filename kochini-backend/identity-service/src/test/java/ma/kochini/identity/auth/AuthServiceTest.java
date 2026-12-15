package ma.kochini.identity.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import ma.kochini.identity.auth.AuthDtos.LoginRequest;
import ma.kochini.identity.auth.AuthDtos.RegisterRequest;
import ma.kochini.identity.auth.AuthDtos.TokenResponse;
import ma.kochini.identity.config.JwtProperties;
import ma.kochini.identity.user.Role;
import ma.kochini.identity.user.User;
import ma.kochini.identity.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.crypto.password.NoOpPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-04T10:00:00Z");

    private UserRepository users;
    private RefreshTokenRepository refreshTokens;
    private TokenService tokens;
    private AuthService auth;

    @BeforeEach
    @SuppressWarnings("deprecation")
    void setUp() {
        users = mock(UserRepository.class);
        refreshTokens = mock(RefreshTokenRepository.class);
        tokens = mock(TokenService.class);
        when(tokens.accessToken(any())).thenReturn("access");
        when(tokens.newRefreshToken()).thenReturn("refresh-1", "refresh-2");
        when(tokens.accessTtlSeconds()).thenReturn(900L);
        PasswordEncoder plain = NoOpPasswordEncoder.getInstance();
        auth = new AuthService(users, refreshTokens, plain, tokens,
                new JwtProperties(null, "k", Duration.ofMinutes(15), Duration.ofDays(30)), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static User user(String email, String password) {
        return new User(UUID.randomUUID(), email, password, "Sara", Role.USER, NOW);
    }

    private static int status(Throwable t) {
        return ((ResponseStatusException) t).getStatusCode().value();
    }

    @Test
    void registerNormalizesEmailCreatesAthleteAndIssuesTokens() {
        TokenResponse res = auth.register(new RegisterRequest(" Sara ", "  Sara@Example.COM ", "secret123"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("sara@example.com");
        assertThat(saved.getValue().getName()).isEqualTo("Sara");
        assertThat(saved.getValue().getRole()).isEqualTo(Role.USER);
        assertThat(saved.getValue().isOnboarded()).isFalse();
        assertThat(res.accessToken()).isEqualTo("access");
        assertThat(res.refreshToken()).isEqualTo("refresh-1");
        assertThat(res.user().role()).isEqualTo("user");
        verify(refreshTokens).save(any(RefreshToken.class));
    }

    @Test
    void registerWithTakenEmailIsAConflict() {
        when(users.existsByEmail("sara@example.com")).thenReturn(true);
        assertThatThrownBy(() -> auth.register(new RegisterRequest("Sara", "sara@example.com", "secret123")))
                .satisfies(t -> assertThat(status(t)).isEqualTo(409));
        verify(users, never()).save(any());
    }

    @Test
    void loginWithWrongPasswordOrUnknownEmailGivesTheSameError() {
        when(users.findByEmail("sara@example.com")).thenReturn(Optional.of(user("sara@example.com", "right-pass1")));
        when(users.findByEmail("nobody@example.com")).thenReturn(Optional.empty());

        Throwable wrong = org.assertj.core.api.Assertions.catchThrowable(() -> auth.login(new LoginRequest("sara@example.com", "wrong-pass1")));
        Throwable unknown = org.assertj.core.api.Assertions.catchThrowable(() -> auth.login(new LoginRequest("nobody@example.com", "whatever1")));

        assertThat(status(wrong)).isEqualTo(401);
        assertThat(status(unknown)).isEqualTo(401);
        assertThat(((ResponseStatusException) wrong).getReason()).isEqualTo(((ResponseStatusException) unknown).getReason());
    }

    @Test
    void suspendedAccountCannotLogIn() {
        User u = user("sara@example.com", "right-pass1");
        u.setStatus(User.Status.SUSPENDED);
        when(users.findByEmail("sara@example.com")).thenReturn(Optional.of(u));
        assertThatThrownBy(() -> auth.login(new LoginRequest("SARA@example.com", "right-pass1")))
                .satisfies(t -> assertThat(status(t)).isEqualTo(HttpStatus.FORBIDDEN.value()));
    }

    @Test
    void refreshRotatesTheToken() {
        User u = user("sara@example.com", "p");
        RefreshToken stored = new RefreshToken(u.getId(), TokenService.hash("old"), NOW.minusSeconds(60), NOW.plus(Duration.ofDays(1)));
        when(refreshTokens.findByTokenHash(TokenService.hash("old"))).thenReturn(Optional.of(stored));
        when(users.findById(u.getId())).thenReturn(Optional.of(u));

        TokenResponse res = auth.refresh("old");

        assertThat(res.refreshToken()).isEqualTo("refresh-1");
        assertThat(stored.getRevokedAt()).isEqualTo(NOW);
    }

    @Test
    void reusingARotatedTokenClosesEverySession() {
        UUID userId = UUID.randomUUID();
        RefreshToken stored = new RefreshToken(userId, TokenService.hash("old"), NOW.minusSeconds(60), NOW.plus(Duration.ofDays(1)));
        stored.revoke(NOW.minusSeconds(30));
        when(refreshTokens.findByTokenHash(anyString())).thenReturn(Optional.of(stored));

        assertThatThrownBy(() -> auth.refresh("old")).satisfies(t -> assertThat(status(t)).isEqualTo(401));
        verify(refreshTokens).deleteByUserId(userId);
        verify(tokens, never()).accessToken(any());
    }

    @Test
    void expiredRefreshTokenIsRejected() {
        RefreshToken stored = new RefreshToken(UUID.randomUUID(), TokenService.hash("old"), NOW.minus(Duration.ofDays(31)), NOW.minusSeconds(1));
        when(refreshTokens.findByTokenHash(anyString())).thenReturn(Optional.of(stored));
        assertThatThrownBy(() -> auth.refresh("old")).satisfies(t -> assertThat(status(t)).isEqualTo(401));
    }

    @Test
    void refreshForSuspendedUserIsRejected() {
        User u = user("sara@example.com", "p");
        u.setStatus(User.Status.SUSPENDED);
        RefreshToken stored = new RefreshToken(u.getId(), TokenService.hash("old"), NOW, NOW.plus(Duration.ofDays(1)));
        when(refreshTokens.findByTokenHash(anyString())).thenReturn(Optional.of(stored));
        when(users.findById(u.getId())).thenReturn(Optional.of(u));
        assertThatThrownBy(() -> auth.refresh("old")).satisfies(t -> assertThat(status(t)).isEqualTo(401));
    }
}

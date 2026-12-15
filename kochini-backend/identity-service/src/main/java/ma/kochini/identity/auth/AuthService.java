package ma.kochini.identity.auth;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import ma.kochini.common.web.ApiErrors;
import ma.kochini.identity.auth.AuthDtos.LoginRequest;
import ma.kochini.identity.auth.AuthDtos.RegisterRequest;
import ma.kochini.identity.auth.AuthDtos.TokenResponse;
import ma.kochini.identity.config.JwtProperties;
import ma.kochini.identity.user.Role;
import ma.kochini.identity.user.User;
import ma.kochini.identity.user.UserDto;
import ma.kochini.identity.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {
    static final String BAD_CREDENTIALS = "Email or password is incorrect. Check both and try again.";

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwords;
    private final TokenService tokens;
    private final JwtProperties props;
    private final Clock clock;
    /** Compared against when the email is unknown, so both cases take the same time (no account probing). */
    private final String dummyHash;

    public AuthService(UserRepository users, RefreshTokenRepository refreshTokens, PasswordEncoder passwords,
                       TokenService tokens, JwtProperties props, Clock clock) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwords = passwords;
        this.tokens = tokens;
        this.props = props;
        this.clock = clock;
        this.dummyHash = passwords.encode("timing-equalizer-" + UUID.randomUUID());
    }

    static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional
    public TokenResponse register(RegisterRequest req) {
        String email = normalizeEmail(req.email());
        if (users.existsByEmail(email)) {
            throw ApiErrors.conflict("An account already uses this email.");
        }
        User u = new User(UUID.randomUUID(), email, passwords.encode(req.password()), req.name().trim(), Role.USER, clock.instant());
        users.save(u);
        return issue(u);
    }

    @Transactional
    public TokenResponse login(LoginRequest req) {
        User u = users.findByEmail(normalizeEmail(req.email())).orElse(null);
        boolean ok = passwords.matches(req.password(), u != null ? u.getPasswordHash() : dummyHash);
        if (u == null || !ok) {
            throw ApiErrors.unauthorized(BAD_CREDENTIALS);
        }
        if (u.getStatus() == User.Status.SUSPENDED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This account is suspended. Contact support.");
        }
        if (passwords.upgradeEncoding(u.getPasswordHash())) {
            u.setPasswordHash(passwords.encode(req.password()));
        }
        return issue(u);
    }

    /**
     * Rotates the refresh token: the old one stops working. If a token that was already rotated is presented again,
     * someone else may hold a copy, so every session of that user is closed.
     */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public TokenResponse refresh(String refreshToken) {
        Instant now = clock.instant();
        RefreshToken stored = refreshTokens.findByTokenHash(TokenService.hash(refreshToken))
                .orElseThrow(() -> ApiErrors.unauthorized("Your session has ended. Log in again."));
        if (stored.getRevokedAt() != null) {
            refreshTokens.deleteByUserId(stored.getUserId());
            throw ApiErrors.unauthorized("Your session has ended. Log in again.");
        }
        if (!stored.isUsable(now)) {
            throw ApiErrors.unauthorized("Your session has ended. Log in again.");
        }
        User u = users.findById(stored.getUserId())
                .filter(x -> x.getStatus() == User.Status.ACTIVE)
                .orElseThrow(() -> ApiErrors.unauthorized("Your session has ended. Log in again."));
        stored.revoke(now);
        return issue(u);
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokens.findByTokenHash(TokenService.hash(refreshToken)).ifPresent(t -> t.revoke(clock.instant()));
    }

    private TokenResponse issue(User u) {
        String refresh = tokens.newRefreshToken();
        Instant now = clock.instant();
        refreshTokens.save(new RefreshToken(u.getId(), TokenService.hash(refresh), now, now.plus(props.refreshTtl())));
        return new TokenResponse(tokens.accessToken(u), refresh, tokens.accessTtlSeconds(), UserDto.of(u));
    }
}

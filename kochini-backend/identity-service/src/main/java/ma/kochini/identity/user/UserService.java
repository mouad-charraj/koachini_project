package ma.kochini.identity.user;

import java.util.Locale;
import java.util.UUID;
import ma.kochini.common.web.ApiErrors;
import ma.kochini.identity.auth.RefreshTokenRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {
    private final UserRepository repo;
    private final RefreshTokenRepository refreshTokens;

    public UserService(UserRepository repo, RefreshTokenRepository refreshTokens) {
        this.repo = repo;
        this.refreshTokens = refreshTokens;
    }

    @Transactional(readOnly = true)
    public User get(UUID id) {
        return repo.findById(id).orElseThrow(() -> ApiErrors.notFound("User"));
    }

    @Transactional
    public User updateProfile(UUID id, UserController.ProfileUpdate p) {
        User u = get(id);
        if (p.name() != null) u.setName(p.name().trim());
        if (p.onboarded() != null) u.setOnboarded(p.onboarded());
        if (p.goal() != null) u.setGoal(p.goal());
        if (p.level() != null) u.setLevel(p.level());
        if (p.timezone() != null) u.setTimezone(p.timezone());
        return u;
    }

    @Transactional(readOnly = true)
    public Page<User> search(String q, Pageable pageable) {
        return repo.search(q == null || q.isBlank() ? null : q.trim(), pageable);
    }

    @Transactional
    public User adminUpdate(UUID actorId, UUID id, UserController.AdminUpdate p) {
        if (actorId.equals(id)) {
            throw ApiErrors.badRequest("Admins cannot change their own role or status.");
        }
        User u = get(id);
        if (p.role() != null) u.setRole(Role.valueOf(p.role().toUpperCase(Locale.ROOT)));
        if (p.status() != null) u.setStatus(User.Status.valueOf(p.status().toUpperCase(Locale.ROOT)));
        if (p.role() != null || p.status() != null) {
            // Forces a new login: the next access token carries the new role, a suspended account gets none.
            refreshTokens.deleteByUserId(id);
        }
        return u;
    }
}

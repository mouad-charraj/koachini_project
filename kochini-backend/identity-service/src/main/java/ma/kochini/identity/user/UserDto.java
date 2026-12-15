package ma.kochini.identity.user;

import java.time.Instant;
import java.util.UUID;

/** What the web client knows about an account (matches Session/UserProfile in the frontend). */
public record UserDto(UUID id, String name, String email, String role, String plan, String status,
                      boolean onboarded, String goal, String level, String timezone, Instant createdAt) {

    public static UserDto of(User u) {
        return new UserDto(u.getId(), u.getName(), u.getEmail(), u.getRole().claim(),
                u.getPlan().name().toLowerCase(), u.getStatus().name().toLowerCase(),
                u.isOnboarded(), u.getGoal(), u.getLevel(), u.getTimezone(), u.getCreatedAt());
    }
}

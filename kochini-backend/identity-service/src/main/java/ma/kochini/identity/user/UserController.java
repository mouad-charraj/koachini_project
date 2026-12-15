package ma.kochini.identity.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import ma.kochini.common.security.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService users;

    public UserController(UserService users) {
        this.users = users;
    }

    /** Fields a person may change about themselves. Role, plan and status are not here on purpose. */
    public record ProfileUpdate(
            @Size(min = 1, max = 80, message = "Use 1 to 80 characters.") String name,
            Boolean onboarded,
            @Pattern(regexp = "lose|maintain|gain|strength", message = "Unknown goal.") String goal,
            @Pattern(regexp = "beginner|intermediate|advanced", message = "Unknown level.") String level,
            @Size(max = 64) String timezone) {}

    /** Admin-only changes (FIT-160 user management). */
    public record AdminUpdate(
            @Pattern(regexp = "user|coach|admin", message = "Unknown role.") String role,
            @Pattern(regexp = "active|suspended", message = "Unknown status.") String status) {}

    @GetMapping("/me")
    public UserDto me(@AuthenticationPrincipal Jwt jwt) {
        return UserDto.of(users.get(CurrentUser.from(jwt).id()));
    }

    @PatchMapping("/me")
    public UserDto updateMe(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProfileUpdate body) {
        return UserDto.of(users.updateProfile(CurrentUser.from(jwt).id(), body));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public Page<UserDto> list(@RequestParam(required = false) String q,
                              @RequestParam(defaultValue = "0") int page,
                              @RequestParam(defaultValue = "50") int size) {
        return users.search(q, PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 200))).map(UserDto::of);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserDto adminUpdate(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody AdminUpdate body) {
        return UserDto.of(users.adminUpdate(CurrentUser.from(jwt).id(), id, body));
    }
}

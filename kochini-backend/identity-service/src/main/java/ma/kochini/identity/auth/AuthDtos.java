package ma.kochini.identity.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.kochini.identity.user.UserDto;

public final class AuthDtos {
    private AuthDtos() {}

    /** Same rules as the registration form (FIT-019). */
    public record RegisterRequest(
            @NotBlank(message = "Enter the name you want your coach to see.") @Size(max = 80, message = "Use at most 80 characters.") String name,
            @NotBlank(message = "Enter an email address like name@example.com.") @Email(message = "Enter an email address like name@example.com.") @Size(max = 254) String email,
            @NotBlank(message = "Use at least 8 characters.")
            @Size(min = 8, max = 128, message = "Use 8 to 128 characters.")
            @Pattern(regexp = ".*\\d.*", message = "Add at least one number.") String password) {}

    public record LoginRequest(@NotBlank String email, @NotBlank @Size(max = 128) String password) {}

    public record RefreshRequest(@NotBlank @Size(max = 128) String refreshToken) {}

    public record TokenResponse(String accessToken, String refreshToken, String tokenType, long expiresIn, UserDto user) {
        public TokenResponse(String accessToken, String refreshToken, long expiresIn, UserDto user) {
            this(accessToken, refreshToken, "Bearer", expiresIn, user);
        }
    }
}

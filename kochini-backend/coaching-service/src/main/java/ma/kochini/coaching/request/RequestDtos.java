package ma.kochini.coaching.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;

public final class RequestDtos {
    private RequestDtos() {}

    public record NewRequest(
            @NotNull UUID coachId,
            @NotBlank(message = "Tell the coach what you want help with.") @Size(max = 1000) String message,
            boolean shareData) {}

    public record RequestDto(UUID id, UUID athleteId, String athleteName, UUID coachId, String coachName,
                             String message, boolean shareData, String status, Instant createdAt, Instant decidedAt) {
        static RequestDto of(CoachingRequest r, String coachName) {
            return new RequestDto(r.getId(), r.getAthleteId(), r.getAthleteName(), r.getCoachId(), coachName, r.getMessage(),
                    r.isShareData(), r.getStatus().name().toLowerCase(), r.getCreatedAt(), r.getDecidedAt());
        }
    }
}

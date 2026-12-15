package ma.kochini.coaching.coach;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import ma.kochini.coaching.request.CoachingRequest;
import ma.kochini.coaching.request.CoachingRequestRepository;
import ma.kochini.common.security.CurrentUser;
import ma.kochini.common.web.ApiErrors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/coaches")
public class CoachController {
    private final CoachProfileRepository coaches;
    private final CoachingRequestRepository requests;

    public CoachController(CoachProfileRepository coaches, CoachingRequestRepository requests) {
        this.coaches = coaches;
        this.requests = requests;
    }

    public record CoachDto(UUID id, String name, String specialty, String bio, String slots, Double rating,
                           long clients, boolean acceptingClients) {}

    public record ProfileUpdate(@NotBlank @Size(max = 80) String specialty, @Size(max = 1000) String bio,
                                @Size(max = 120) String slots, boolean acceptingClients) {}

    private static CoachDto dto(CoachProfile c, long clients) {
        return new CoachDto(c.getUserId(), c.getName(), c.getSpecialty(), c.getBio(), c.getSlots(), c.getRating(), clients, c.isAcceptingClients());
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<CoachDto> list() {
        Map<UUID, Long> counts = new HashMap<>();
        for (Object[] row : requests.countByCoachWithStatus(CoachingRequest.Status.ACCEPTED)) counts.put((UUID) row[0], (Long) row[1]);
        return coaches.findAllByOrderByNameAsc().stream().map(c -> dto(c, counts.getOrDefault(c.getUserId(), 0L))).toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public CoachDto get(@PathVariable UUID id) {
        CoachProfile c = coaches.findById(id).orElseThrow(() -> ApiErrors.notFound("Coach"));
        return dto(c, requests.countByCoachIdAndStatus(id, CoachingRequest.Status.ACCEPTED));
    }

    /** A coach creates or edits their own public profile; the name comes from their account. */
    @PutMapping("/me")
    @PreAuthorize("hasRole('COACH')")
    @Transactional
    public CoachDto upsertMine(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProfileUpdate body) {
        CurrentUser me = CurrentUser.from(jwt);
        CoachProfile c = coaches.findById(me.id()).orElseGet(() -> coaches.save(new CoachProfile(me.id())));
        c.setName(me.name());
        c.setSpecialty(body.specialty().trim());
        c.setBio(body.bio());
        c.setSlots(body.slots());
        c.setAcceptingClients(body.acceptingClients());
        return dto(c, requests.countByCoachIdAndStatus(me.id(), CoachingRequest.Status.ACCEPTED));
    }
}

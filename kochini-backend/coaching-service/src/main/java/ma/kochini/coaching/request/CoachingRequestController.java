package ma.kochini.coaching.request;

import jakarta.validation.Valid;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import ma.kochini.coaching.coach.CoachProfile;
import ma.kochini.coaching.coach.CoachProfileRepository;
import ma.kochini.coaching.request.CoachingRequest.Status;
import ma.kochini.coaching.request.RequestDtos.NewRequest;
import ma.kochini.coaching.request.RequestDtos.RequestDto;
import ma.kochini.common.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/coaching-requests")
public class CoachingRequestController {
    private final CoachingService service;
    private final CoachProfileRepository coaches;

    public CoachingRequestController(CoachingService service, CoachProfileRepository coaches) {
        this.service = service;
        this.coaches = coaches;
    }

    private List<RequestDto> dtos(List<CoachingRequest> list) {
        Map<UUID, String> names = coaches.findAllById(list.stream().map(CoachingRequest::getCoachId).distinct().toList())
                .stream().collect(Collectors.toMap(CoachProfile::getUserId, CoachProfile::getName));
        return list.stream().map(r -> RequestDto.of(r, names.get(r.getCoachId()))).toList();
    }

    private RequestDto dto(CoachingRequest r) {
        return dtos(List.of(r)).getFirst();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('USER')")
    public RequestDto create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody NewRequest body) {
        return dto(service.create(CurrentUser.from(jwt), body));
    }

    /** Requests the caller sent, newest first. */
    @GetMapping("/mine")
    public List<RequestDto> mine(@AuthenticationPrincipal Jwt jwt) {
        return dtos(service.mine(CurrentUser.from(jwt).id()));
    }

    @PostMapping("/{id}/cancel")
    public RequestDto cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return dto(service.cancel(CurrentUser.from(jwt).id(), id));
    }

    /** Coach inbox; {@code status=accepted} lists the coach's current clients. */
    @GetMapping("/incoming")
    @PreAuthorize("hasRole('COACH')")
    public List<RequestDto> incoming(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "pending") List<String> status) {
        Set<Status> wanted = EnumSet.noneOf(Status.class);
        for (String s : status) wanted.add(Status.valueOf(s.toUpperCase()));
        return dtos(service.incoming(CurrentUser.from(jwt).id(), wanted));
    }

    @PostMapping("/{id}/accept")
    @PreAuthorize("hasRole('COACH')")
    public RequestDto accept(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return dto(service.accept(CurrentUser.from(jwt).id(), id));
    }

    @PostMapping("/{id}/decline")
    @PreAuthorize("hasRole('COACH')")
    public RequestDto decline(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return dto(service.decline(CurrentUser.from(jwt).id(), id));
    }
}

package ma.kochini.training.workout;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import ma.kochini.common.security.CurrentUser;
import ma.kochini.training.workout.WorkoutDtos.CompleteRequest;
import ma.kochini.training.workout.WorkoutDtos.PersonalRecord;
import ma.kochini.training.workout.WorkoutDtos.WorkoutDto;
import ma.kochini.training.workout.WorkoutDtos.WorkoutRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The caller's own workouts (FIT-044..049). */
@RestController
@RequestMapping("/api/workouts")
public class WorkoutController {
    private final WorkoutService service;

    public WorkoutController(WorkoutService service) {
        this.service = service;
    }

    private static UUID me(Jwt jwt) {
        return CurrentUser.from(jwt).id();
    }

    @GetMapping
    public List<WorkoutDto> list(@AuthenticationPrincipal Jwt jwt,
                                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                 @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.list(me(jwt), from, to).stream().map(WorkoutDto::of).toList();
    }

    @GetMapping("/records")
    public List<PersonalRecord> records(@AuthenticationPrincipal Jwt jwt) {
        return service.records(me(jwt));
    }

    @GetMapping("/{id}")
    public WorkoutDto get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return WorkoutDto.of(service.get(me(jwt), id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WorkoutDto create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody WorkoutRequest body) {
        return WorkoutDto.of(service.create(me(jwt), body));
    }

    @PutMapping("/{id}")
    public WorkoutDto update(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody WorkoutRequest body) {
        return WorkoutDto.of(service.update(me(jwt), id, body));
    }

    @PostMapping("/{id}/complete")
    public WorkoutDto complete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @Valid @RequestBody CompleteRequest body) {
        return WorkoutDto.of(service.complete(me(jwt), id, body));
    }

    @PostMapping("/{id}/skip")
    public WorkoutDto skip(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return WorkoutDto.of(service.skip(me(jwt), id));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.delete(me(jwt), id);
    }
}

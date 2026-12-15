package ma.kochini.training.exercise;

import jakarta.validation.Valid;
import java.util.List;
import ma.kochini.common.security.CurrentUser;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/exercises")
public class ExerciseController {
    private final ExerciseService service;

    public ExerciseController(ExerciseService service) {
        this.service = service;
    }

    @GetMapping
    public List<ExerciseDto> list(@AuthenticationPrincipal Jwt jwt,
                                  @RequestParam(required = false) String q,
                                  @RequestParam(required = false) String muscle,
                                  @RequestParam(required = false) String equipment,
                                  @RequestParam(required = false) String difficulty,
                                  @RequestParam(required = false) String status) {
        return service.list(new ExerciseService.Filter(q, muscle, equipment, difficulty, status), CurrentUser.from(jwt).isAdmin())
                .stream().map(ExerciseDto::of).toList();
    }

    @GetMapping("/{id}")
    public ExerciseDto get(@AuthenticationPrincipal Jwt jwt, @PathVariable String id) {
        return ExerciseDto.of(service.get(id, CurrentUser.from(jwt).isAdmin()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public ExerciseDto create(@Valid @RequestBody ExerciseDto body) {
        return ExerciseDto.of(service.create(body));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ExerciseDto update(@PathVariable String id, @Valid @RequestBody ExerciseDto body) {
        return ExerciseDto.of(service.update(id, body));
    }
}

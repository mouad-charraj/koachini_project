package ma.kochini.nutrition.goal;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import ma.kochini.common.security.CurrentUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/nutrition/goals")
public class GoalController {
    /** Used until the person (or later their coach) sets their own. */
    static final Goals DEFAULT = new Goals(1950, 140, 190, 65);

    private final NutritionGoalRepository repo;

    public GoalController(NutritionGoalRepository repo) {
        this.repo = repo;
    }

    public record Goals(@Min(800) @Max(8000) int kcal, @Min(0) @Max(500) int protein,
                        @Min(0) @Max(1000) int carbs, @Min(0) @Max(400) int fat) {}

    @GetMapping
    @Transactional(readOnly = true)
    public Goals get(@AuthenticationPrincipal Jwt jwt) {
        return repo.findById(CurrentUser.from(jwt).id())
                .map(g -> new Goals(g.getKcal(), g.getProtein(), g.getCarbs(), g.getFat()))
                .orElse(DEFAULT);
    }

    @PutMapping
    @Transactional
    public Goals put(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody Goals body) {
        UUID me = CurrentUser.from(jwt).id();
        NutritionGoal g = repo.findById(me).orElseGet(() -> repo.save(new NutritionGoal(me, body.kcal(), body.protein(), body.carbs(), body.fat())));
        g.set(body.kcal(), body.protein(), body.carbs(), body.fat());
        return body;
    }
}

package ma.kochini.nutrition.food;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import ma.kochini.common.security.CurrentUser;
import ma.kochini.nutrition.off.OffImporter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/foods")
public class FoodController {
    private final FoodService foods;
    private final OffImporter importer;

    public FoodController(FoodService foods, OffImporter importer) {
        this.foods = foods;
        this.importer = importer;
    }

    @GetMapping
    public List<FoodDto> search(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "") String q,
                                @RequestParam(defaultValue = "0") int page) {
        return foods.search(q, CurrentUser.from(jwt).id(), page).stream().map(FoodDto::of).toList();
    }

    @GetMapping("/{id}")
    public FoodDto get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return FoodDto.of(foods.get(id, CurrentUser.from(jwt).id()));
    }

    @GetMapping("/barcode/{code}")
    public FoodDto byBarcode(@PathVariable String code) {
        return FoodDto.of(foods.byBarcode(code));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public FoodDto create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody FoodDto.CustomFood body) {
        return FoodDto.of(foods.createCustom(CurrentUser.from(jwt).id(), body));
    }

    public record ImportRequest(@NotEmpty @Size(max = 50) List<@Size(min = 2, max = 60) String> terms) {}

    /** Admin: pull more products from Open Food Facts in the background. */
    @PostMapping("/import")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> startImport(@Valid @RequestBody ImportRequest body) {
        boolean started = importer.startBulk(body.terms());
        return ResponseEntity.status(started ? HttpStatus.ACCEPTED : HttpStatus.CONFLICT)
                .body(Map.of("started", started, "running", importer.isBulkRunning()));
    }
}

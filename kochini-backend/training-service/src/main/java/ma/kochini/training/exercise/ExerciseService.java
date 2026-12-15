package ma.kochini.training.exercise;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import ma.kochini.common.web.ApiErrors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExerciseService {
    private final ExerciseRepository repo;

    public ExerciseService(ExerciseRepository repo) {
        this.repo = repo;
    }

    public record Filter(String q, String muscle, String equipment, String difficulty, String status) {}

    /** Athletes and coaches only see published exercises; admins can ask for any status (content management). */
    @Transactional(readOnly = true)
    public List<Exercise> list(Filter f, boolean admin) {
        String q = f.q() == null ? null : f.q().trim().toLowerCase(Locale.ROOT);
        String status = admin ? f.status() : "published";
        return repo.findAllByOrderByNameAsc().stream()
                .filter(e -> status == null || status.equals(e.getStatus()))
                .filter(e -> q == null || q.isEmpty() || e.getName().toLowerCase(Locale.ROOT).contains(q))
                .filter(e -> f.muscle() == null || f.muscle().equals(e.getPrimaryMuscle()) || e.getSecondaryMuscles().contains(f.muscle()))
                .filter(e -> f.equipment() == null || f.equipment().equals(e.getEquipment()))
                .filter(e -> f.difficulty() == null || f.difficulty().equals(e.getDifficulty()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Exercise get(String id, boolean admin) {
        return repo.findById(id)
                .filter(e -> admin || "published".equals(e.getStatus()))
                .orElseThrow(() -> ApiErrors.notFound("Exercise"));
    }

    @Transactional
    public Exercise create(ExerciseDto dto) {
        String base = slug(dto.name());
        String id = base;
        for (int i = 2; repo.existsById(id); i++) id = base + "-" + i;
        Exercise e = new Exercise(id);
        apply(e, dto);
        return repo.save(e);
    }

    @Transactional
    public Exercise update(String id, ExerciseDto dto) {
        Exercise e = repo.findById(id).orElseThrow(() -> ApiErrors.notFound("Exercise"));
        apply(e, dto);
        return e;
    }

    private void apply(Exercise e, ExerciseDto d) {
        e.setName(d.name().trim());
        e.setPrimaryMuscle(d.primary());
        e.setSecondaryMuscles(d.secondary() == null ? List.of() : d.secondary().stream().filter(m -> !m.equals(d.primary())).distinct().toList());
        e.setEquipment(d.equipment());
        e.setType(d.type());
        e.setDifficulty(d.difficulty());
        e.setSteps(d.steps() == null ? List.of() : d.steps());
        e.setAlternatives(d.alternatives() == null ? List.of()
                : d.alternatives().stream().filter(Objects::nonNull).filter(a -> !a.equals(e.getId())).filter(repo::existsById).distinct().toList());
        e.setStatus(d.status() == null ? "draft" : d.status());
    }

    static String slug(String name) {
        String s = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        return s.isEmpty() ? "exercise" : s.substring(0, Math.min(s.length(), 60));
    }
}

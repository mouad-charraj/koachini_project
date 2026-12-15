package ma.kochini.training.exercise;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class ExerciseServiceTest {
    private ExerciseRepository repo;
    private ExerciseService service;

    private static Exercise ex(String id, String name, String primary, List<String> secondary, String equipment, String status) {
        Exercise e = new Exercise(id);
        e.setName(name);
        e.setPrimaryMuscle(primary);
        e.setSecondaryMuscles(secondary);
        e.setEquipment(equipment);
        e.setDifficulty("Beginner");
        e.setStatus(status);
        return e;
    }

    @BeforeEach
    void setUp() {
        repo = mock(ExerciseRepository.class);
        when(repo.findAllByOrderByNameAsc()).thenReturn(List.of(
                ex("back-squat", "Back squat", "Quads", List.of("Glutes", "Core"), "Barbell", "published"),
                ex("hip-thrust", "Hip thrust", "Glutes", List.of("Hamstrings"), "Barbell", "published"),
                ex("seated-press", "Seated dumbbell press", "Shoulders", List.of(), "Dumbbell", "draft")));
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        service = new ExerciseService(repo);
    }

    @Test
    void muscleFilterMatchesPrimaryAndSecondary() {
        assertThat(service.list(new ExerciseService.Filter(null, "Glutes", null, null, null), false))
                .extracting(Exercise::getId).containsExactly("back-squat", "hip-thrust");
    }

    @Test
    void athletesNeverSeeDrafts() {
        assertThat(service.list(new ExerciseService.Filter(null, null, null, null, "draft"), false))
                .extracting(Exercise::getStatus).containsOnly("published");
        when(repo.findById("seated-press")).thenReturn(Optional.of(ex("seated-press", "S", "Shoulders", List.of(), "Dumbbell", "draft")));
        assertThatThrownBy(() -> service.get("seated-press", false)).isInstanceOf(ResponseStatusException.class);
        assertThat(service.get("seated-press", true).getId()).isEqualTo("seated-press");
    }

    @Test
    void adminCanFilterByStatusAndSearchByName() {
        assertThat(service.list(new ExerciseService.Filter("PRESS", null, null, null, "draft"), true))
                .extracting(Exercise::getId).containsExactly("seated-press");
    }

    @Test
    void createMakesAUniqueSlugAndDropsUnknownAlternatives() {
        when(repo.existsById("back-squat")).thenReturn(true);
        when(repo.existsById("back-squat-2")).thenReturn(false);
        ExerciseDto dto = new ExerciseDto(null, "Back Squat", "Quads", List.of("Quads", "Glutes"), "Barbell", "Strength",
                "Advanced", List.of("Brace."), List.of("back-squat", "ghost"), null);

        Exercise created = service.create(dto);

        assertThat(created.getId()).isEqualTo("back-squat-2");
        assertThat(created.getSecondaryMuscles()).containsExactly("Glutes");
        assertThat(created.getAlternatives()).containsExactly("back-squat");
        assertThat(created.getStatus()).isEqualTo("draft");
    }

    @Test
    void slugHandlesAccentsAndSymbols() {
        assertThat(ExerciseService.slug("Développé couché (barre)")).isEqualTo("developpe-couche-barre");
        assertThat(ExerciseService.slug("!!!")).isEqualTo("exercise");
    }
}

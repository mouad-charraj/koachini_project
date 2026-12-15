package ma.kochini.training.workout;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class WorkoutExercisesConverterTest {
    private final WorkoutExercisesConverter converter = new WorkoutExercisesConverter();

    @Test
    void roundTripsThroughJson() {
        List<WorkoutExercise> value = List.of(new WorkoutExercise("plank",
                List.of(new WorkoutExercise.Set(45, 0, 7.5, true)), 60, "hold"));
        String json = converter.convertToDatabaseColumn(value);
        assertThat(json).contains("\"exerciseId\":\"plank\"");
        assertThat(converter.convertToEntityAttribute(json)).isEqualTo(value);
    }

    @Test
    void nullBecomesEmptyList() {
        assertThat(converter.convertToDatabaseColumn(null)).isEqualTo("[]");
        assertThat(converter.convertToEntityAttribute(null)).isEmpty();
    }
}

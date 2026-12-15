package ma.kochini.training.workout;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.List;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Converter
class WorkoutExercisesConverter implements AttributeConverter<List<WorkoutExercise>, String> {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<WorkoutExercise>> TYPE = new TypeReference<>() {};

    @Override
    public String convertToDatabaseColumn(List<WorkoutExercise> value) {
        return JSON.writeValueAsString(value == null ? List.of() : value);
    }

    @Override
    public List<WorkoutExercise> convertToEntityAttribute(String json) {
        return json == null ? List.of() : JSON.readValue(json, TYPE);
    }
}

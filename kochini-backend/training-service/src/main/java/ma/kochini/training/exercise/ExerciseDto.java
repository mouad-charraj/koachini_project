package ma.kochini.training.exercise;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Field names match the Exercise type of the web client ("primary", "secondary"). */
public record ExerciseDto(
        String id,
        @NotBlank @Size(max = 80) String name,
        @NotBlank @Pattern(regexp = ExerciseDto.MUSCLE) String primary,
        List<@Pattern(regexp = ExerciseDto.MUSCLE) String> secondary,
        @NotBlank @Pattern(regexp = "Barbell|Dumbbell|Machine|Cable|Bodyweight|Kettlebell|Band") String equipment,
        @NotBlank @Pattern(regexp = "Strength|Hypertrophy|Conditioning|Mobility") String type,
        @NotBlank @Pattern(regexp = "Beginner|Intermediate|Advanced") String difficulty,
        @Size(max = 12) List<@NotBlank @Size(max = 300) String> steps,
        List<String> alternatives,
        @Pattern(regexp = "published|draft|archived") String status) {

    static final String MUSCLE = "Chest|Back|Shoulders|Biceps|Triceps|Quads|Hamstrings|Glutes|Calves|Core";

    public static ExerciseDto of(Exercise e) {
        return new ExerciseDto(e.getId(), e.getName(), e.getPrimaryMuscle(), e.getSecondaryMuscles(), e.getEquipment(),
                e.getType(), e.getDifficulty(), e.getSteps(), e.getAlternatives(), e.getStatus());
    }
}

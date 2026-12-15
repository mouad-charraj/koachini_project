package ma.kochini.training.workout;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** One exercise inside a workout, with its sets. Stored as JSON in the workout row. */
public record WorkoutExercise(
        @NotBlank String exerciseId,
        @NotNull @Size(max = 20) List<@Valid Set> sets,
        @Min(0) @Max(900) int restSec,
        @Size(max = 300) String note) {

    public record Set(
            @Min(0) @Max(1000) int reps,
            @DecimalMin("0") @DecimalMax("1000") double weight,
            @DecimalMin("1") @DecimalMax("10") Double rpe,
            Boolean done) {}
}

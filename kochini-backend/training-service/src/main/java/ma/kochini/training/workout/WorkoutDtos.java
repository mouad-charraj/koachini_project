package ma.kochini.training.workout;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class WorkoutDtos {
    private WorkoutDtos() {}

    public record WorkoutDto(UUID id, String name, LocalDate date, String status, Integer durationMin,
                             String assignedBy, List<WorkoutExercise> exercises) {
        static WorkoutDto of(Workout w) {
            return new WorkoutDto(w.getId(), w.getName(), w.getDate(), w.getStatus(), w.getDurationMin(), w.getAssignedBy(), w.getExercises());
        }
    }

    public record WorkoutRequest(
            @NotBlank(message = "Give the workout a name.") @Size(max = 80) String name,
            @NotNull(message = "Pick a day.") LocalDate date,
            @NotNull @Size(max = 30) List<@Valid WorkoutExercise> exercises) {}

    public record CompleteRequest(
            @Min(1) @Max(600) int durationMin,
            @NotNull @Size(max = 30) List<@Valid WorkoutExercise> exercises) {}

    /** Heaviest completed set per exercise (FIT-048). */
    public record PersonalRecord(String exerciseId, double weight, int reps, LocalDate date) {}
}

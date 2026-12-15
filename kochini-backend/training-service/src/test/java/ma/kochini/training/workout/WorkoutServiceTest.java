package ma.kochini.training.workout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ma.kochini.training.exercise.ExerciseRepository;
import ma.kochini.training.workout.WorkoutDtos.CompleteRequest;
import ma.kochini.training.workout.WorkoutDtos.PersonalRecord;
import ma.kochini.training.workout.WorkoutDtos.WorkoutRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class WorkoutServiceTest {
    private static final UUID SARA = UUID.randomUUID();
    private static final UUID OMAR = UUID.randomUUID();

    private WorkoutRepository repo;
    private ExerciseRepository exercises;
    private WorkoutService service;

    @BeforeEach
    void setUp() {
        repo = mock(WorkoutRepository.class);
        exercises = mock(ExerciseRepository.class);
        when(exercises.existsById("back-squat")).thenReturn(true);
        when(exercises.existsById("bench-press")).thenReturn(true);
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        service = new WorkoutService(repo, exercises, Clock.fixed(Instant.parse("2026-11-04T08:00:00Z"), ZoneOffset.UTC));
    }

    private static int status(Throwable t) {
        return ((ResponseStatusException) t).getStatusCode().value();
    }

    private static WorkoutExercise ex(String id, double... weightsAt5Reps) {
        List<WorkoutExercise.Set> sets = java.util.Arrays.stream(weightsAt5Reps).mapToObj(w -> new WorkoutExercise.Set(5, w, null, true)).toList();
        return new WorkoutExercise(id, sets, 120, null);
    }

    private static Workout done(UUID owner, LocalDate date, WorkoutExercise... list) {
        Workout w = new Workout(UUID.randomUUID(), owner, Instant.now());
        w.setName("Lower A");
        w.setDate(date);
        w.setExercises(List.of(list));
        w.setStatus(Workout.DONE);
        return w;
    }

    @Test
    void createStoresAPlannedWorkoutForTheCaller() {
        Workout w = service.create(SARA, new WorkoutRequest(" Upper A ", LocalDate.parse("2026-11-05"), List.of(ex("bench-press", 40))));
        assertThat(w.getOwnerId()).isEqualTo(SARA);
        assertThat(w.getName()).isEqualTo("Upper A");
        assertThat(w.getStatus()).isEqualTo(Workout.PLANNED);
    }

    @Test
    void unknownExerciseIsRejected() {
        assertThatThrownBy(() -> service.create(SARA, new WorkoutRequest("X", LocalDate.parse("2026-11-05"), List.of(ex("moon-jump", 1)))))
                .satisfies(t -> assertThat(status(t)).isEqualTo(400));
        verify(repo, never()).save(any());
    }

    @Test
    void someoneElsesWorkoutLooksMissing() {
        UUID id = UUID.randomUUID();
        when(repo.findByIdAndOwnerId(id, OMAR)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(OMAR, id)).satisfies(t -> assertThat(status(t)).isEqualTo(404));
    }

    @Test
    void completingTwiceIsAConflict() {
        Workout w = done(SARA, LocalDate.parse("2026-11-02"), ex("back-squat", 60));
        when(repo.findByIdAndOwnerId(w.getId(), SARA)).thenReturn(Optional.of(w));
        assertThatThrownBy(() -> service.complete(SARA, w.getId(), new CompleteRequest(50, w.getExercises())))
                .satisfies(t -> assertThat(status(t)).isEqualTo(409));
    }

    @Test
    void completeMarksDoneWithDuration() {
        Workout w = new Workout(UUID.randomUUID(), SARA, Instant.now());
        w.setName("Lower A");
        w.setDate(LocalDate.parse("2026-11-04"));
        when(repo.findByIdAndOwnerId(w.getId(), SARA)).thenReturn(Optional.of(w));

        service.complete(SARA, w.getId(), new CompleteRequest(58, List.of(ex("back-squat", 60, 62.5))));

        assertThat(w.getStatus()).isEqualTo(Workout.DONE);
        assertThat(w.getDurationMin()).isEqualTo(58);
        assertThat(w.getExercises()).hasSize(1);
    }

    @Test
    void rangeIsValidated() {
        assertThatThrownBy(() -> service.list(SARA, LocalDate.parse("2026-11-10"), LocalDate.parse("2026-11-01")))
                .satisfies(t -> assertThat(status(t)).isEqualTo(400));
        assertThatThrownBy(() -> service.list(SARA, LocalDate.parse("2024-01-01"), LocalDate.parse("2026-11-01")))
                .satisfies(t -> assertThat(status(t)).isEqualTo(400));
    }

    @Test
    void personalRecordIsTheHeaviestCompletedSetAndKeepsTheFirstDay() {
        List<Workout> history = List.of(
                done(SARA, LocalDate.parse("2026-10-28"), ex("back-squat", 60, 60, 60)),
                done(SARA, LocalDate.parse("2026-11-02"), ex("back-squat", 60, 62.5, 65), ex("bench-press", 40)),
                done(SARA, LocalDate.parse("2026-11-03"), ex("back-squat", 65)));

        List<PersonalRecord> prs = WorkoutService.personalRecords(history);

        assertThat(prs).containsExactlyInAnyOrder(
                new PersonalRecord("back-squat", 65, 5, LocalDate.parse("2026-11-02")),
                new PersonalRecord("bench-press", 40, 5, LocalDate.parse("2026-11-02")));
    }

    @Test
    void setsMarkedNotDoneDoNotCount() {
        WorkoutExercise squat = new WorkoutExercise("back-squat",
                List.of(new WorkoutExercise.Set(5, 60, null, true), new WorkoutExercise.Set(5, 100, null, false)), 120, null);
        assertThat(WorkoutService.personalRecords(List.of(done(SARA, LocalDate.parse("2026-11-02"), squat))))
                .extracting(PersonalRecord::weight).containsExactly(60.0);
    }
}

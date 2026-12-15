package ma.kochini.training.workout;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import ma.kochini.common.web.ApiErrors;
import ma.kochini.training.exercise.ExerciseRepository;
import ma.kochini.training.workout.WorkoutDtos.CompleteRequest;
import ma.kochini.training.workout.WorkoutDtos.PersonalRecord;
import ma.kochini.training.workout.WorkoutDtos.WorkoutRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Every query is scoped to the owner: another athlete's workout id answers 404, never 403, so ids leak nothing. */
@Service
public class WorkoutService {
    private static final int MAX_RANGE_DAYS = 366;

    private final WorkoutRepository repo;
    private final ExerciseRepository exercises;
    private final Clock clock;

    public WorkoutService(WorkoutRepository repo, ExerciseRepository exercises, Clock clock) {
        this.repo = repo;
        this.exercises = exercises;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Workout> list(UUID owner, LocalDate from, LocalDate to) {
        if (to.isBefore(from)) throw ApiErrors.badRequest("'to' must be on or after 'from'.");
        if (from.plusDays(MAX_RANGE_DAYS).isBefore(to)) throw ApiErrors.badRequest("Ask for at most one year at a time.");
        return repo.findByOwnerIdAndDateBetweenOrderByDateAsc(owner, from, to);
    }

    @Transactional(readOnly = true)
    public Workout get(UUID owner, UUID id) {
        return repo.findByIdAndOwnerId(id, owner).orElseThrow(() -> ApiErrors.notFound("Workout"));
    }

    @Transactional
    public Workout create(UUID owner, WorkoutRequest req) {
        checkExercises(req.exercises());
        Workout w = new Workout(UUID.randomUUID(), owner, clock.instant());
        w.setName(req.name().trim());
        w.setDate(req.date());
        w.setExercises(req.exercises());
        return repo.save(w);
    }

    @Transactional
    public Workout update(UUID owner, UUID id, WorkoutRequest req) {
        Workout w = get(owner, id);
        if (!Workout.PLANNED.equals(w.getStatus())) throw ApiErrors.conflict("Only planned workouts can be edited.");
        checkExercises(req.exercises());
        w.setName(req.name().trim());
        w.setDate(req.date());
        w.setExercises(req.exercises());
        return w;
    }

    @Transactional
    public Workout complete(UUID owner, UUID id, CompleteRequest req) {
        Workout w = get(owner, id);
        if (Workout.DONE.equals(w.getStatus())) throw ApiErrors.conflict("This workout is already logged.");
        checkExercises(req.exercises());
        w.setExercises(req.exercises());
        w.setDurationMin(req.durationMin());
        w.setStatus(Workout.DONE);
        return w;
    }

    @Transactional
    public Workout skip(UUID owner, UUID id) {
        Workout w = get(owner, id);
        if (!Workout.PLANNED.equals(w.getStatus())) throw ApiErrors.conflict("Only planned workouts can be skipped.");
        w.setStatus(Workout.SKIPPED);
        return w;
    }

    @Transactional
    public void delete(UUID owner, UUID id) {
        repo.delete(get(owner, id));
    }

    @Transactional(readOnly = true)
    public List<PersonalRecord> records(UUID owner) {
        return personalRecords(repo.findByOwnerIdAndStatusOrderByDateAsc(owner, Workout.DONE));
    }

    /** Best set per exercise: highest weight, then most reps at that weight; the first day it happened wins ties. */
    static List<PersonalRecord> personalRecords(List<Workout> done) {
        Comparator<PersonalRecord> better = Comparator.comparingDouble(PersonalRecord::weight).thenComparingInt(PersonalRecord::reps);
        Map<String, PersonalRecord> best = new HashMap<>();
        for (Workout w : done) {
            for (WorkoutExercise we : w.getExercises()) {
                for (WorkoutExercise.Set s : we.sets()) {
                    if (s.reps() <= 0 || Boolean.FALSE.equals(s.done())) continue;
                    PersonalRecord candidate = new PersonalRecord(we.exerciseId(), s.weight(), s.reps(), w.getDate());
                    best.merge(we.exerciseId(), candidate, (a, b) -> better.compare(b, a) > 0 ? b : a);
                }
            }
        }
        return best.values().stream().sorted(Comparator.comparing(PersonalRecord::date).reversed()).toList();
    }

    private void checkExercises(List<WorkoutExercise> list) {
        for (WorkoutExercise we : list) {
            if (!exercises.existsById(we.exerciseId())) {
                throw ApiErrors.badRequest("Unknown exercise '" + we.exerciseId() + "'.");
            }
        }
    }
}

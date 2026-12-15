package ma.kochini.training.workout;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkoutRepository extends JpaRepository<Workout, UUID> {
    List<Workout> findByOwnerIdAndDateBetweenOrderByDateAsc(UUID ownerId, LocalDate from, LocalDate to);

    List<Workout> findByOwnerIdAndStatusOrderByDateAsc(UUID ownerId, String status);

    Optional<Workout> findByIdAndOwnerId(UUID id, UUID ownerId);
}

package ma.kochini.training.exercise;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExerciseRepository extends JpaRepository<Exercise, String> {
    List<Exercise> findAllByOrderByNameAsc();
}

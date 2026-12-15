package ma.kochini.nutrition.goal;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NutritionGoalRepository extends JpaRepository<NutritionGoal, UUID> {}

package ma.kochini.nutrition.goal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Daily targets (FIT-056). One row per user, created on first change. */
@Entity
@Table(name = "nutrition_goals")
public class NutritionGoal {
    @Id
    @Column(name = "owner_id")
    private UUID ownerId;

    @Column(nullable = false) private int kcal;
    @Column(nullable = false) private int protein;
    @Column(nullable = false) private int carbs;
    @Column(nullable = false) private int fat;

    protected NutritionGoal() {}

    public NutritionGoal(UUID ownerId, int kcal, int protein, int carbs, int fat) {
        this.ownerId = ownerId;
        set(kcal, protein, carbs, fat);
    }

    public final void set(int kcal, int protein, int carbs, int fat) {
        this.kcal = kcal;
        this.protein = protein;
        this.carbs = carbs;
        this.fat = fat;
    }

    public int getKcal() { return kcal; }
    public int getProtein() { return protein; }
    public int getCarbs() { return carbs; }
    public int getFat() { return fat; }
}

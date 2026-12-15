package ma.kochini.nutrition.diary;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import ma.kochini.nutrition.food.Food;

/** One food eaten at one meal on one local day (FIT-054). */
@Entity
@Table(name = "meal_entries")
public class MealEntry {
    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(nullable = false)
    private LocalDate date;

    @Column(nullable = false)
    private String slot;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "food_id")
    private Food food;

    /** In the food's unit (g or ml). */
    @Column(nullable = false)
    private double qty;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected MealEntry() {}

    public MealEntry(UUID ownerId, LocalDate date, String slot, Food food, double qty, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.ownerId = ownerId;
        this.date = date;
        this.slot = slot;
        this.food = food;
        this.qty = qty;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getOwnerId() { return ownerId; }
    public LocalDate getDate() { return date; }
    public String getSlot() { return slot; }
    public Food getFood() { return food; }
    public double getQty() { return qty; }
    public void setQty(double qty) { this.qty = qty; }
}

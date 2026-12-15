package ma.kochini.nutrition.diary;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.util.UUID;
import ma.kochini.nutrition.food.FoodDto;

public final class DiaryDtos {
    private DiaryDtos() {}

    static final String SLOT = "Breakfast|Lunch|Dinner|Snacks";

    public record EntryDto(UUID id, LocalDate date, String slot, double qty, FoodDto food) {
        static EntryDto of(MealEntry m) {
            return new EntryDto(m.getId(), m.getDate(), m.getSlot(), m.getQty(), FoodDto.of(m.getFood()));
        }
    }

    public record AddEntry(
            @NotNull LocalDate date,
            @NotNull @Pattern(regexp = SLOT, message = "Unknown meal.") String slot,
            @NotNull UUID foodId,
            @DecimalMin(value = "0.1", message = "Enter a quantity.") @DecimalMax("5000") double qty) {}

    public record UpdateEntry(@DecimalMin(value = "0.1", message = "Enter a quantity.") @DecimalMax("5000") double qty) {}

    /** Copy a meal (or the whole day when slot is empty) from one day to another (FIT-058). */
    public record CopyRequest(@NotNull LocalDate from, @NotNull LocalDate to,
                              @Pattern(regexp = SLOT, message = "Unknown meal.") String slot) {}
}

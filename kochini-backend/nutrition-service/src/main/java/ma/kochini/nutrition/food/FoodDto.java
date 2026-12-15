package ma.kochini.nutrition.food;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** Matches the Food type of the web client, plus photo and extra nutrients when Open Food Facts has them. */
public record FoodDto(UUID id, String name, String brand, double per, String unit,
                      double kcal, double protein, double carbs, double fat,
                      Double fiber, Double sugars, Double salt, String nutriScore,
                      String imageUrl, String thumbUrl, String barcode, String source, boolean custom) {

    public static FoodDto of(Food f) {
        return new FoodDto(f.getId(), f.getName(), f.getBrand(), f.getPer(), f.getUnit(), f.getKcal(), f.getProtein(),
                f.getCarbs(), f.getFat(), f.getFiber(), f.getSugars(), f.getSalt(), f.getNutriScore(),
                f.getImageUrl(), f.getThumbUrl(), f.getBarcode(), f.getSource().name().toLowerCase(),
                f.getSource() == Food.Source.CUSTOM);
    }

    /** A food a user types in themselves (FIT-053). */
    public record CustomFood(
            @NotBlank(message = "Give the food a name.") @Size(max = 120) String name,
            @Size(max = 80) String brand,
            @DecimalMin(value = "1", message = "Portion must be at least 1.") @DecimalMax("2000") double per,
            @Pattern(regexp = "g|ml", message = "Use g or ml.") String unit,
            @DecimalMin("0") @DecimalMax("9000") double kcal,
            @DecimalMin("0") @DecimalMax("2000") double protein,
            @DecimalMin("0") @DecimalMax("2000") double carbs,
            @DecimalMin("0") @DecimalMax("2000") double fat) {}
}

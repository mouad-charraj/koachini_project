package ma.kochini.nutrition.off;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.InputStream;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import ma.kochini.nutrition.food.Food;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class OffMapperTest {
    private static final Instant NOW = Instant.parse("2026-11-04T10:00:00Z");

    private static OffProduct fixture() throws Exception {
        try (InputStream in = OffMapperTest.class.getResourceAsStream("/off/product-complete.json")) {
            return JsonMapper.builder().build().readValue(in, OffProduct.Envelope.class).product();
        }
    }

    private static OffProduct product(Map<String, Object> nutriments, String imageUrl, String unit) {
        return new OffProduct("3017624010701", "Hazelnut spread", null, null, "Brand", unit, "100g", null, imageUrl, null, nutriments);
    }

    @Test
    void mapsACompleteProductPer100g() throws Exception {
        Food f = OffMapper.toFood(fixture(), NOW).orElseThrow();

        assertThat(f.getSource()).isEqualTo(Food.Source.OFF);
        assertThat(f.getBarcode()).isEqualTo("6111242100992");
        assertThat(f.getName()).isEqualTo("Yaourt grec nature"); // empty main name falls back to the French one
        assertThat(f.getBrand()).isEqualTo("Jaouda");
        assertThat(f.getPer()).isEqualTo(100);
        assertThat(f.getUnit()).isEqualTo("g");
        assertThat(f.getKcal()).isEqualTo(73);
        assertThat(f.getProtein()).isEqualTo(10);
        assertThat(f.getCarbs()).isEqualTo(3.9); // "3,9" with a decimal comma
        assertThat(f.getFat()).isEqualTo(2.0);
        assertThat(f.getSugars()).isEqualTo(3.9);
        assertThat(f.getFiber()).isNull();
        assertThat(f.getNutriScore()).isEqualTo("b");
        assertThat(f.getImageUrl()).endsWith("front_fr.12.400.jpg");
        assertThat(f.getThumbUrl()).endsWith("front_fr.12.200.jpg");
    }

    @Test
    void energyInKilojoulesIsConverted() {
        Map<String, Object> n = new HashMap<>(Map.of("energy-kj_100g", 2228, "proteins_100g", 6.3, "carbohydrates_100g", 57.5, "fat_100g", 30.9));
        assertThat(OffMapper.toFood(product(n, null, "g"), NOW)).get().extracting(Food::getKcal).isEqualTo(533.0);
    }

    @Test
    void incompleteOrImpossibleNutritionIsSkipped() {
        assertThat(OffMapper.toFood(product(Map.of("energy-kcal_100g", 100, "proteins_100g", 1), null, "g"), NOW)).isEmpty();
        assertThat(OffMapper.toFood(product(Map.of("energy-kcal_100g", 2000, "proteins_100g", 1, "carbohydrates_100g", 1, "fat_100g", 1), null, "g"), NOW)).isEmpty();
        assertThat(OffMapper.toFood(product(Map.of("energy-kcal_100g", 100, "proteins_100g", 60, "carbohydrates_100g", 60, "fat_100g", 1), null, "g"), NOW)).isEmpty();
        assertThat(OffMapper.toFood(product(Map.of("energy-kcal_100g", -5, "proteins_100g", 1, "carbohydrates_100g", 1, "fat_100g", 1), null, "g"), NOW)).isEmpty();
        assertThat(OffMapper.toFood(null, NOW)).isEmpty();
    }

    @Test
    void imagesFromOtherHostsAreDropped() {
        Map<String, Object> n = Map.of("energy-kcal_100g", 40, "proteins_100g", 0, "carbohydrates_100g", 10, "fat_100g", 0);
        assertThat(OffMapper.toFood(product(n, "https://evil.example/x.jpg", "g"), NOW).orElseThrow().getImageUrl()).isNull();
        assertThat(OffMapper.toFood(product(n, "http://images.openfoodfacts.org/x.jpg", "g"), NOW).orElseThrow().getImageUrl()).isNull();
        assertThat(OffMapper.safeImage("https://images.openfoodfacts.org/images/products/1/front.400.jpg\"onerror=x")).isNull();
    }

    @Test
    void drinksAreMeasuredInMillilitres() {
        Map<String, Object> n = Map.of("energy-kcal_100g", 45, "proteins_100g", 0.7, "carbohydrates_100g", 10, "fat_100g", 0.1);
        assertThat(OffMapper.toFood(product(n, null, "cl"), NOW).orElseThrow().getUnit()).isEqualTo("ml");
    }

    @Test
    void barcodeFormat() {
        assertThat(OffMapper.isBarcode("3017624010701")).isTrue();
        assertThat(OffMapper.isBarcode("1234567")).isFalse();
        assertThat(OffMapper.isBarcode("12345678a")).isFalse();
        assertThat(OffMapper.isBarcode("../../etc")).isFalse();
    }
}

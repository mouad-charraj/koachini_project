package ma.kochini.nutrition.off;

import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import ma.kochini.nutrition.food.Food;

/**
 * Turns an Open Food Facts product into a {@link Food} with values per 100 g (or 100 ml for drinks).
 * Products without a name or without energy, protein, carbs and fat per 100 g are skipped: a diary built on
 * half-filled entries would be wrong. OFF data is user-contributed, so values are range-checked too.
 */
public final class OffMapper {
    /** Photos are only accepted from the OFF image host, which is also the only image origin the web client's CSP allows. */
    private static final Pattern IMAGE_URL = Pattern.compile("^https://images\\.openfoodfacts\\.org/[A-Za-z0-9/._-]+$");
    private static final Pattern BARCODE = Pattern.compile("^\\d{8,14}$");
    private static final double KJ_PER_KCAL = 4.184;

    private OffMapper() {}

    public static boolean isBarcode(String s) {
        return s != null && BARCODE.matcher(s).matches();
    }

    public static Optional<Food> toFood(OffProduct p, java.time.Instant now) {
        if (p == null || !isBarcode(p.code()) || p.nutriments() == null) return Optional.empty();
        String name = firstNonBlank(p.productName(), p.productNameEn(), p.productNameFr());
        if (name == null) return Optional.empty();

        Map<String, Object> n = p.nutriments();
        Double kcal = number(n, "energy-kcal_100g");
        if (kcal == null) {
            Double kj = number(n, "energy-kj_100g");
            if (kj == null) kj = number(n, "energy_100g"); // OFF's "energy" is in kJ
            if (kj != null) kcal = kj / KJ_PER_KCAL;
        }
        Double protein = number(n, "proteins_100g");
        Double carbs = number(n, "carbohydrates_100g");
        Double fat = number(n, "fat_100g");
        if (kcal == null || protein == null || carbs == null || fat == null) return Optional.empty();
        if (kcal > 950 || protein + carbs + fat > 101) return Optional.empty(); // impossible per 100 g

        Food f = new Food(UUID.randomUUID(), Food.Source.OFF, now);
        f.setBarcode(p.code());
        f.setName(clip(name, 120));
        f.setBrand(clip(firstBrand(p.brands()), 80));
        f.setPer(100);
        f.setUnit("ml".equalsIgnoreCase(p.quantityUnit()) || "cl".equalsIgnoreCase(p.quantityUnit())
                || "l".equalsIgnoreCase(p.quantityUnit()) ? "ml" : "g");
        f.setKcal(round(kcal, 0));
        f.setProtein(round(protein, 1));
        f.setCarbs(round(carbs, 1));
        f.setFat(round(fat, 1));
        f.setFiber(roundOrNull(number(n, "fiber_100g")));
        f.setSugars(roundOrNull(number(n, "sugars_100g")));
        f.setSalt(roundOrNull(number(n, "salt_100g")));
        String grade = p.nutriscoreGrade() == null ? null : p.nutriscoreGrade().toLowerCase(Locale.ROOT);
        f.setNutriScore(grade != null && grade.matches("[a-e]") ? grade : null);
        f.setImageUrl(safeImage(p.imageFrontUrl()));
        f.setThumbUrl(safeImage(p.imageFrontSmallUrl() != null ? p.imageFrontSmallUrl() : p.imageFrontUrl()));
        return Optional.of(f);
    }

    static Double number(Map<String, Object> n, String key) {
        Object v = n.get(key);
        double d;
        if (v instanceof Number num) d = num.doubleValue();
        else if (v instanceof String s && !s.isBlank()) {
            try { d = Double.parseDouble(s.trim().replace(',', '.')); } catch (NumberFormatException e) { return null; }
        } else return null;
        return Double.isFinite(d) && d >= 0 ? d : null;
    }

    static String safeImage(String url) {
        return url != null && IMAGE_URL.matcher(url).matches() ? url : null;
    }

    private static String firstBrand(String brands) {
        if (brands == null) return null;
        String first = brands.split(",")[0].trim();
        return first.isEmpty() ? null : first;
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) if (v != null && !v.isBlank()) return v.trim();
        return null;
    }

    private static String clip(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    private static double round(double v, int digits) {
        double k = Math.pow(10, digits);
        return Math.round(v * k) / k;
    }

    private static Double roundOrNull(Double v) {
        return v == null ? null : round(v, 1);
    }
}

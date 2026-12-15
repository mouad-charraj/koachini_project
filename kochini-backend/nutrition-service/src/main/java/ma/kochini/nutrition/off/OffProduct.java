package ma.kochini.nutrition.off;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

/** The subset of an Open Food Facts product we read. Unknown fields are ignored. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record OffProduct(
        String code,
        @JsonProperty("product_name") String productName,
        @JsonProperty("product_name_en") String productNameEn,
        @JsonProperty("product_name_fr") String productNameFr,
        String brands,
        @JsonProperty("product_quantity_unit") String quantityUnit,
        @JsonProperty("nutrition_data_per") String nutritionDataPer,
        @JsonProperty("nutriscore_grade") String nutriscoreGrade,
        @JsonProperty("image_front_url") String imageFrontUrl,
        @JsonProperty("image_front_small_url") String imageFrontSmallUrl,
        Map<String, Object> nutriments) {

    /** Fields requested from the API, so responses stay small. */
    public static final String FIELDS = "code,product_name,product_name_en,product_name_fr,brands,product_quantity_unit,"
            + "nutrition_data_per,nutriscore_grade,image_front_url,image_front_small_url,nutriments";

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Envelope(Integer status, OffProduct product) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SearchResponse(java.util.List<Hit> hits) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Hit(String code) {}
}

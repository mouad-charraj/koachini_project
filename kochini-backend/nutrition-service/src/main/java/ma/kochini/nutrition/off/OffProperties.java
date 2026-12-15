package ma.kochini.nutrition.off;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Open Food Facts (https://world.openfoodfacts.org, data under ODbL, photos CC BY-SA).
 *
 * @param enabled          master switch for every call to Open Food Facts
 * @param productUrl       product API (nutrition values, photos), limit about 100 requests/min
 * @param searchUrl        full-text search API, used only to find barcodes
 * @param userAgent        OFF asks every client to identify itself: "AppName/Version (contact)"
 * @param liveSearch       when a search finds few local foods, look the term up on OFF and keep what it returns
 * @param liveLimit        products fetched per live lookup
 * @param importOnStartup  fill the database in the background when it holds fewer than {@code importMinFoods} products
 * @param importTerms      search terms for that import
 * @param importPerTerm    products kept per term
 * @param requestDelay     pause between product calls during the background import (rate limit)
 */
@ConfigurationProperties("kochini.off")
public record OffProperties(
        @DefaultValue("true") boolean enabled,
        @DefaultValue("https://world.openfoodfacts.org") String productUrl,
        @DefaultValue("https://search.openfoodfacts.org") String searchUrl,
        @DefaultValue("KochiniFitness/0.1 (student project)") String userAgent,
        @DefaultValue("5s") Duration timeout,
        @DefaultValue("true") boolean liveSearch,
        @DefaultValue("6") int liveLimit,
        @DefaultValue("false") boolean importOnStartup,
        @DefaultValue("200") int importMinFoods,
        @DefaultValue({"greek yogurt", "oats", "chicken breast", "rice", "pasta", "bread", "milk", "cheese", "eggs",
                "tuna", "olive oil", "peanut butter", "hummus", "lentils", "chickpeas", "almonds", "banana", "orange juice",
                "dark chocolate", "protein bar", "whey protein", "granola", "couscous", "dates", "sardines"}) List<String> importTerms,
        @DefaultValue("12") int importPerTerm,
        @DefaultValue("700ms") Duration requestDelay) {}

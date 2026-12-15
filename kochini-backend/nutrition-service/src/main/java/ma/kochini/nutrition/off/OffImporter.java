package ma.kochini.nutrition.off;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import ma.kochini.nutrition.food.Food;
import ma.kochini.nutrition.food.FoodRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * Copies Open Food Facts products into our database. Products are fetched one by one (the search index has no
 * nutrition values) and only complete ones are kept; see {@link OffMapper}.
 */
@Component
public class OffImporter {
    private static final Logger log = LoggerFactory.getLogger(OffImporter.class);

    private final OpenFoodFactsClient client;
    private final FoodRepository foods;
    private final OffProperties props;
    private final Clock clock;
    private final AtomicBoolean bulkRunning = new AtomicBoolean();

    public OffImporter(OpenFoodFactsClient client, FoodRepository foods, OffProperties props, Clock clock) {
        this.client = client;
        this.foods = foods;
        this.props = props;
        this.clock = clock;
    }

    /** Imports up to {@code limit} new products matching {@code term}; returns how many were added. */
    public int importSearch(String term, int limit, Duration delay) {
        if (!props.enabled()) return 0;
        int added = 0;
        for (String code : client.searchBarcodes(term, limit * 2)) {
            if (added >= limit) break;
            if (foods.existsByBarcode(code)) continue;
            if (fetchAndSave(code).isPresent()) added++;
            pause(delay);
        }
        return added;
    }

    /** Local product for this barcode, or a fresh copy from Open Food Facts. */
    public Optional<Food> byBarcode(String code) {
        Optional<Food> local = foods.findByBarcode(code);
        if (local.isPresent() || !props.enabled()) return local;
        return fetchAndSave(code);
    }

    private Optional<Food> fetchAndSave(String code) {
        Optional<Food> food = client.product(code).flatMap(p -> OffMapper.toFood(p, clock.instant()));
        if (food.isEmpty()) return Optional.empty();
        try {
            return Optional.of(foods.save(food.get()));
        } catch (DataIntegrityViolationException raced) { // another request imported it first
            return foods.findByBarcode(code);
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void importOnStartup() {
        if (props.enabled() && props.importOnStartup() && foods.countBySource(Food.Source.OFF) < props.importMinFoods()) {
            startBulk(props.importTerms());
        }
    }

    /** Runs a bulk import in the background. Returns false when one is already running. */
    public boolean startBulk(List<String> terms) {
        if (!props.enabled() || !bulkRunning.compareAndSet(false, true)) return false;
        Thread.ofVirtual().name("off-import").start(() -> {
            int total = 0;
            try {
                for (String term : terms) {
                    int n = importSearch(term, props.importPerTerm(), props.requestDelay());
                    total += n;
                    log.info("Open Food Facts import: '{}' added {} products", term, n);
                }
            } catch (RuntimeException e) {
                log.error("Open Food Facts import stopped", e);
            } finally {
                bulkRunning.set(false);
                log.info("Open Food Facts import finished: {} products added", total);
            }
        });
        return true;
    }

    public boolean isBulkRunning() {
        return bulkRunning.get();
    }

    private static void pause(Duration d) {
        if (d.isZero() || d.isNegative()) return;
        try {
            Thread.sleep(d);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}

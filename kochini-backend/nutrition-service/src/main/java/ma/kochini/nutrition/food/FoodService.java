package ma.kochini.nutrition.food;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import ma.kochini.common.web.ApiErrors;
import ma.kochini.nutrition.off.OffImporter;
import ma.kochini.nutrition.off.OffMapper;
import ma.kochini.nutrition.off.OffProperties;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
public class FoodService {
    static final int PAGE_SIZE = 25;
    static final int LIVE_THRESHOLD = 5;
    private static final Duration LOOKUP_MEMORY = Duration.ofHours(12);

    private final FoodRepository repo;
    private final OffImporter importer;
    private final OffProperties props;
    private final Clock clock;
    /** Terms already sent to Open Food Facts recently, so typing the same thing twice costs one call. */
    private final Map<String, Instant> recentLookups = new ConcurrentHashMap<>();

    public FoodService(FoodRepository repo, OffImporter importer, OffProperties props, Clock clock) {
        this.repo = repo;
        this.importer = importer;
        this.props = props;
        this.clock = clock;
    }

    /**
     * Local search first. When it finds fewer than {@value #LIVE_THRESHOLD} foods for a new term, a few matching products
     * are pulled from Open Food Facts, stored, and the search runs again. If OFF is slow or down, local results are returned.
     */
    public List<Food> search(String rawQuery, UUID user, int page) {
        String q = rawQuery == null ? "" : rawQuery.trim();
        if (q.length() > 80) throw ApiErrors.badRequest("Search with at most 80 characters.");
        List<Food> local = repo.search(q, user, PageRequest.of(Math.max(page, 0), PAGE_SIZE));
        if (page == 0 && local.size() < LIVE_THRESHOLD && shouldLookUp(q)) {
            if (importer.importSearch(q, props.liveLimit(), Duration.ZERO) > 0) {
                return repo.search(q, user, PageRequest.of(0, PAGE_SIZE));
            }
        }
        return local;
    }

    private boolean shouldLookUp(String q) {
        if (!props.enabled() || !props.liveSearch() || q.length() < 3) return false;
        Instant now = clock.instant();
        if (recentLookups.size() > 5_000) recentLookups.clear();
        Instant last = recentLookups.put(q.toLowerCase(Locale.ROOT), now);
        return last == null || last.plus(LOOKUP_MEMORY).isBefore(now);
    }

    public Food get(UUID id, UUID user) {
        return repo.findById(id).filter(f -> f.visibleTo(user)).orElseThrow(() -> ApiErrors.notFound("Food"));
    }

    /** Barcode scan or typed EAN (FIT-060). */
    public Food byBarcode(String code) {
        if (!OffMapper.isBarcode(code)) throw ApiErrors.badRequest("A barcode has 8 to 14 digits.");
        return importer.byBarcode(code).orElseThrow(() -> ApiErrors.notFound("No product with this barcode"));
    }

    public Food createCustom(UUID user, FoodDto.CustomFood c) {
        Food f = new Food(UUID.randomUUID(), Food.Source.CUSTOM, clock.instant());
        f.setOwnerId(user);
        f.setName(c.name().trim());
        f.setBrand(c.brand() == null || c.brand().isBlank() ? null : c.brand().trim());
        f.setPer(c.per());
        f.setUnit(c.unit() == null ? "g" : c.unit());
        f.setKcal(c.kcal());
        f.setProtein(c.protein());
        f.setCarbs(c.carbs());
        f.setFat(c.fat());
        return repo.save(f);
    }
}

package ma.kochini.nutrition.diary;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import ma.kochini.common.web.ApiErrors;
import ma.kochini.nutrition.diary.DiaryDtos.AddEntry;
import ma.kochini.nutrition.food.Food;
import ma.kochini.nutrition.food.FoodRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DiaryService {
    private final MealEntryRepository entries;
    private final FoodRepository foods;
    private final Clock clock;

    public DiaryService(MealEntryRepository entries, FoodRepository foods, Clock clock) {
        this.entries = entries;
        this.foods = foods;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<MealEntry> day(UUID owner, LocalDate date) {
        return entries.findDay(owner, date);
    }

    @Transactional
    public MealEntry add(UUID owner, AddEntry req) {
        Food food = foods.findById(req.foodId()).filter(f -> f.visibleTo(owner)).orElseThrow(() -> ApiErrors.notFound("Food"));
        return entries.save(new MealEntry(owner, req.date(), req.slot(), food, req.qty(), clock.instant()));
    }

    @Transactional
    public MealEntry updateQty(UUID owner, UUID id, double qty) {
        MealEntry m = entries.findOwned(id, owner).orElseThrow(() -> ApiErrors.notFound("Diary entry"));
        m.setQty(qty);
        return m;
    }

    @Transactional
    public void delete(UUID owner, UUID id) {
        entries.delete(entries.findOwned(id, owner).orElseThrow(() -> ApiErrors.notFound("Diary entry")));
    }

    @Transactional
    public List<MealEntry> copy(UUID owner, LocalDate from, LocalDate to, String slot) {
        if (from.equals(to)) throw ApiErrors.badRequest("Pick two different days.");
        List<MealEntry> copies = entries.findDay(owner, from).stream()
                .filter(m -> slot == null || slot.equals(m.getSlot()))
                .map(m -> new MealEntry(owner, to, m.getSlot(), m.getFood(), m.getQty(), clock.instant()))
                .toList();
        return entries.saveAll(copies);
    }
}

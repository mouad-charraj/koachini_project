package ma.kochini.nutrition.diary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ma.kochini.nutrition.diary.DiaryDtos.AddEntry;
import ma.kochini.nutrition.food.Food;
import ma.kochini.nutrition.food.FoodRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class DiaryServiceTest {
    private static final UUID SARA = UUID.randomUUID();
    private static final UUID OMAR = UUID.randomUUID();
    private static final LocalDate MON = LocalDate.parse("2026-11-02");
    private static final LocalDate TUE = LocalDate.parse("2026-11-03");

    private MealEntryRepository entries;
    private FoodRepository foods;
    private DiaryService diary;

    @BeforeEach
    void setUp() {
        entries = mock(MealEntryRepository.class);
        foods = mock(FoodRepository.class);
        when(entries.save(any())).thenAnswer(i -> i.getArgument(0));
        when(entries.saveAll(any())).thenAnswer(i -> i.getArgument(0));
        diary = new DiaryService(entries, foods, Clock.systemUTC());
    }

    private static Food custom(UUID owner) {
        Food f = new Food(UUID.randomUUID(), Food.Source.CUSTOM, Instant.now());
        f.setOwnerId(owner);
        return f;
    }

    @Test
    void cannotLogSomeoneElsesCustomFood() {
        Food omars = custom(OMAR);
        when(foods.findById(omars.getId())).thenReturn(Optional.of(omars));
        assertThatThrownBy(() -> diary.add(SARA, new AddEntry(MON, "Lunch", omars.getId(), 100)))
                .isInstanceOf(ResponseStatusException.class);
        verify(entries, never()).save(any());
    }

    @Test
    void addsEntryForTheCaller() {
        Food mine = custom(SARA);
        when(foods.findById(mine.getId())).thenReturn(Optional.of(mine));
        MealEntry m = diary.add(SARA, new AddEntry(MON, "Lunch", mine.getId(), 180));
        assertThat(m.getOwnerId()).isEqualTo(SARA);
        assertThat(m.getQty()).isEqualTo(180);
    }

    @Test
    void copyTakesOnlyTheChosenMeal() {
        Food oats = custom(SARA);
        when(entries.findDay(SARA, MON)).thenReturn(List.of(
                new MealEntry(SARA, MON, "Breakfast", oats, 60, Instant.now()),
                new MealEntry(SARA, MON, "Lunch", oats, 200, Instant.now())));

        List<MealEntry> copied = diary.copy(SARA, MON, TUE, "Breakfast");

        assertThat(copied).singleElement().satisfies(m -> {
            assertThat(m.getDate()).isEqualTo(TUE);
            assertThat(m.getSlot()).isEqualTo("Breakfast");
            assertThat(m.getQty()).isEqualTo(60);
        });
    }

    @Test
    void someoneElsesEntryLooksMissing() {
        UUID id = UUID.randomUUID();
        when(entries.findOwned(id, OMAR)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> diary.updateQty(OMAR, id, 10)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> diary.delete(OMAR, id)).isInstanceOf(ResponseStatusException.class);
    }
}

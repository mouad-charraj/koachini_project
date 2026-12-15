package ma.kochini.nutrition.food;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ma.kochini.nutrition.off.OffImporter;
import ma.kochini.nutrition.off.OffProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.web.server.ResponseStatusException;

class FoodServiceTest {
    private static final UUID SARA = UUID.randomUUID();
    private static final UUID OMAR = UUID.randomUUID();

    private FoodRepository repo;
    private OffImporter importer;
    private FoodService service;

    private static OffProperties props(boolean live) {
        return new OffProperties(true, "https://w", "https://s", "ua", Duration.ofSeconds(1), live, 6, false, 0, List.of(), 1, Duration.ZERO);
    }

    private static Food food(String name) {
        Food f = new Food(UUID.randomUUID(), Food.Source.GENERIC, Instant.now());
        f.setName(name);
        return f;
    }

    @BeforeEach
    void setUp() {
        repo = mock(FoodRepository.class);
        importer = mock(OffImporter.class);
        service = new FoodService(repo, importer, props(true), Clock.fixed(Instant.parse("2026-11-04T10:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void enoughLocalResultsMeansNoOpenFoodFactsCall() {
        when(repo.search(eq("rice"), eq(SARA), any(Pageable.class))).thenReturn(List.of(food("a"), food("b"), food("c"), food("d"), food("e")));
        assertThat(service.search("rice", SARA, 0)).hasSize(5);
        verify(importer, never()).importSearch(anyString(), anyInt(), any());
    }

    @Test
    void fewLocalResultsTriggerOneLiveLookupThenSearchAgain() {
        when(repo.search(eq("skyr"), eq(SARA), any(Pageable.class))).thenReturn(List.of(), List.of(food("Skyr nature")));
        when(importer.importSearch("skyr", 6, Duration.ZERO)).thenReturn(1);

        assertThat(service.search("  skyr ", SARA, 0)).extracting(Food::getName).containsExactly("Skyr nature");
        service.search("SKYR", SARA, 0); // same term again: remembered, no second call
        verify(importer, times(1)).importSearch(anyString(), anyInt(), any());
    }

    @Test
    void shortTermsAndLaterPagesStayLocal() {
        when(repo.search(anyString(), any(), any(Pageable.class))).thenReturn(List.of());
        service.search("ok", SARA, 0);
        service.search("yogurt", SARA, 1);
        verify(importer, never()).importSearch(anyString(), anyInt(), any());
    }

    @Test
    void liveSearchCanBeSwitchedOff() {
        FoodService off = new FoodService(repo, importer, props(false), Clock.systemUTC());
        when(repo.search(anyString(), any(), any(Pageable.class))).thenReturn(List.of());
        off.search("yogurt", SARA, 0);
        verify(importer, never()).importSearch(anyString(), anyInt(), any());
    }

    @Test
    void customFoodsAreOwnedAndPrivate() {
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        Food mine = service.createCustom(SARA, new FoodDto.CustomFood(" Harira ", " ", 250, "ml", 210, 11, 30, 5));
        assertThat(mine.getOwnerId()).isEqualTo(SARA);
        assertThat(mine.getSource()).isEqualTo(Food.Source.CUSTOM);
        assertThat(mine.getName()).isEqualTo("Harira");
        assertThat(mine.getBrand()).isNull();

        when(repo.findById(mine.getId())).thenReturn(Optional.of(mine));
        assertThat(service.get(mine.getId(), SARA)).isSameAs(mine);
        assertThatThrownBy(() -> service.get(mine.getId(), OMAR)).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void barcodeMustBeDigits() {
        assertThatThrownBy(() -> service.byBarcode("abc")).isInstanceOf(ResponseStatusException.class);
        verify(importer, never()).byBarcode(anyString());
    }

    @Test
    void tooLongQueryIsRejected() {
        assertThatThrownBy(() -> service.search("x".repeat(81), SARA, 0)).isInstanceOf(ResponseStatusException.class);
    }
}

package ma.kochini.nutrition.diary;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MealEntryRepository extends JpaRepository<MealEntry, UUID> {
    @Query("select m from MealEntry m join fetch m.food where m.ownerId = :owner and m.date = :date order by m.createdAt")
    List<MealEntry> findDay(@Param("owner") UUID owner, @Param("date") LocalDate date);

    @Query("select m from MealEntry m join fetch m.food where m.id = :id and m.ownerId = :owner")
    Optional<MealEntry> findOwned(@Param("id") UUID id, @Param("owner") UUID owner);
}

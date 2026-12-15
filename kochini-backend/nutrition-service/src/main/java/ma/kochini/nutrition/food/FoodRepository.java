package ma.kochini.nutrition.food;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FoodRepository extends JpaRepository<Food, UUID> {

    /** Shared foods plus the caller's own; the caller's foods and basics first, then products with a photo. */
    @Query("""
            select f from Food f
            where (f.ownerId is null or f.ownerId = :user)
              and (lower(f.name) like lower(concat('%', :q, '%')) or lower(coalesce(f.brand, '')) like lower(concat('%', :q, '%')))
            order by case when f.ownerId is not null then 0 when f.barcode is null then 1 else 2 end,
                     case when f.imageUrl is null then 1 else 0 end,
                     length(f.name), f.name""")
    List<Food> search(@Param("q") String q, @Param("user") UUID user, Pageable page);

    Optional<Food> findByBarcode(String barcode);

    boolean existsByBarcode(String barcode);

    long countBySource(Food.Source source);
}

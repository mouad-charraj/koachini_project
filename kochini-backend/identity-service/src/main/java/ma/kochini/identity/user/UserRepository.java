package ma.kochini.identity.user;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    @Query("""
            select u from User u
            where (:q is null or lower(u.name) like lower(concat('%', :q, '%')) or u.email like lower(concat('%', :q, '%')))
            order by u.createdAt desc""")
    Page<User> search(@Param("q") String q, Pageable pageable);
}

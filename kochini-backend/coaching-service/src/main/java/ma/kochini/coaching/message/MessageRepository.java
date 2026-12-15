package ma.kochini.coaching.message;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    /** Newest first; the caller reverses for display. */
    @Query("""
            select m from Message m
            where (m.senderId = :a and m.recipientId = :b) or (m.senderId = :b and m.recipientId = :a)
            order by m.createdAt desc""")
    List<Message> between(@Param("a") UUID a, @Param("b") UUID b, Pageable page);

    long countBySenderIdAndRecipientIdAndReadAtIsNull(UUID sender, UUID recipient);

    @Modifying
    @Query("update Message m set m.readAt = :now where m.senderId = :sender and m.recipientId = :recipient and m.readAt is null")
    int markRead(@Param("sender") UUID sender, @Param("recipient") UUID recipient, @Param("now") Instant now);
}

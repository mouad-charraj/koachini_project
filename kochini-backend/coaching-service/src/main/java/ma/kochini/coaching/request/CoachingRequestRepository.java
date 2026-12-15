package ma.kochini.coaching.request;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CoachingRequestRepository extends JpaRepository<CoachingRequest, UUID> {
    List<CoachingRequest> findByAthleteIdOrderByCreatedAtDesc(UUID athleteId);

    List<CoachingRequest> findByAthleteIdAndStatusInOrderByCreatedAtDesc(UUID athleteId, Collection<CoachingRequest.Status> status);

    List<CoachingRequest> findByCoachIdAndStatusInOrderByCreatedAtDesc(UUID coachId, Collection<CoachingRequest.Status> status);

    boolean existsByAthleteIdAndCoachIdAndStatus(UUID athleteId, UUID coachId, CoachingRequest.Status status);

    Optional<CoachingRequest> findByAthleteIdAndStatus(UUID athleteId, CoachingRequest.Status status);

    long countByCoachIdAndStatus(UUID coachId, CoachingRequest.Status status);

    @Query("select r.coachId, count(r) from CoachingRequest r where r.status = :status group by r.coachId")
    List<Object[]> countByCoachWithStatus(@Param("status") CoachingRequest.Status status);
}

package ma.kochini.coaching.request;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * An athlete asking a coach for coaching (FIT-077). ACCEPTED means "this coach currently coaches this athlete";
 * an athlete has at most one accepted request at a time, ENDED keeps the history.
 */
@Entity
@Table(name = "coaching_requests")
public class CoachingRequest {
    public enum Status { PENDING, ACCEPTED, DECLINED, CANCELLED, ENDED }

    @Id
    private UUID id;

    @Column(name = "athlete_id", nullable = false)
    private UUID athleteId;

    @Column(name = "athlete_name", nullable = false)
    private String athleteName;

    @Column(name = "coach_id", nullable = false)
    private UUID coachId;

    @Column(nullable = false)
    private String message;

    @Column(name = "share_data", nullable = false)
    private boolean shareData;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.PENDING;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    protected CoachingRequest() {}

    public CoachingRequest(UUID athleteId, String athleteName, UUID coachId, String message, boolean shareData, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.athleteId = athleteId;
        this.athleteName = athleteName;
        this.coachId = coachId;
        this.message = message;
        this.shareData = shareData;
        this.createdAt = createdAt;
    }

    public void decide(Status to, Instant now) {
        this.status = to;
        this.decidedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getAthleteId() { return athleteId; }
    public String getAthleteName() { return athleteName; }
    public UUID getCoachId() { return coachId; }
    public String getMessage() { return message; }
    public boolean isShareData() { return shareData; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDecidedAt() { return decidedAt; }
}

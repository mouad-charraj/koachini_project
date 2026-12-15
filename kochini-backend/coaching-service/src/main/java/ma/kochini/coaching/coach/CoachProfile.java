package ma.kochini.coaching.coach;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

/** Public profile of a coach. The id is the coach's account id in identity-service. */
@Entity
@Table(name = "coach_profiles")
public class CoachProfile {
    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String specialty;

    private String bio;

    /** When the coach is usually available, e.g. "Mon, Wed, Fri evenings". */
    private String slots;

    private Double rating;

    @Column(name = "accepting_clients", nullable = false)
    private boolean acceptingClients = true;

    protected CoachProfile() {}

    public CoachProfile(UUID userId) {
        this.userId = userId;
    }

    public UUID getUserId() { return userId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getSpecialty() { return specialty; }
    public void setSpecialty(String specialty) { this.specialty = specialty; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public String getSlots() { return slots; }
    public void setSlots(String slots) { this.slots = slots; }
    public Double getRating() { return rating; }
    public boolean isAcceptingClients() { return acceptingClients; }
    public void setAcceptingClients(boolean acceptingClients) { this.acceptingClients = acceptingClients; }
}

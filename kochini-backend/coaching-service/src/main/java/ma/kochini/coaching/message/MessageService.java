package ma.kochini.coaching.message;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import ma.kochini.coaching.coach.CoachProfile;
import ma.kochini.coaching.coach.CoachProfileRepository;
import ma.kochini.coaching.request.CoachingRequest;
import ma.kochini.coaching.request.CoachingRequest.Status;
import ma.kochini.coaching.request.CoachingRequestRepository;
import ma.kochini.common.security.CurrentUser;
import ma.kochini.common.web.ApiErrors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chat between an athlete and their coach. Writing needs a current (accepted) coaching relationship;
 * reading also works after it ended, so the history stays available. Anyone else gets 404.
 */
@Service
public class MessageService {
    static final int PAGE = 200;
    private static final List<Status> READABLE = List.of(Status.ACCEPTED, Status.ENDED);

    private final MessageRepository messages;
    private final CoachingRequestRepository requests;
    private final CoachProfileRepository coaches;
    private final Clock clock;

    public MessageService(MessageRepository messages, CoachingRequestRepository requests, CoachProfileRepository coaches, Clock clock) {
        this.messages = messages;
        this.requests = requests;
        this.coaches = coaches;
        this.clock = clock;
    }

    public record Partner(UUID id, String name, boolean active) {}

    public record Conversation(UUID partnerId, String partnerName, boolean active, String lastMessage, Instant lastAt, long unread) {}

    /** People the caller can talk to: their coach (athlete) or their clients (coach), current first. */
    @Transactional(readOnly = true)
    public List<Partner> partners(CurrentUser me) {
        Map<UUID, Partner> out = new LinkedHashMap<>();
        List<CoachingRequest> rels = new ArrayList<>();
        rels.addAll(requests.findByAthleteIdAndStatusInOrderByCreatedAtDesc(me.id(), READABLE));
        rels.addAll(requests.findByCoachIdAndStatusInOrderByCreatedAtDesc(me.id(), READABLE));
        rels.sort(Comparator.comparing((CoachingRequest r) -> r.getStatus() != Status.ACCEPTED));
        for (CoachingRequest r : rels) {
            boolean iAmCoach = r.getCoachId().equals(me.id());
            UUID other = iAmCoach ? r.getAthleteId() : r.getCoachId();
            String name = iAmCoach ? r.getAthleteName() : coaches.findById(r.getCoachId()).map(CoachProfile::getName).orElse("Coach");
            out.putIfAbsent(other, new Partner(other, name, r.getStatus() == Status.ACCEPTED));
        }
        return List.copyOf(out.values());
    }

    @Transactional(readOnly = true)
    public List<Conversation> conversations(CurrentUser me) {
        return partners(me).stream().map(p -> {
            List<Message> last = messages.between(me.id(), p.id(), PageRequest.of(0, 1));
            Message m = last.isEmpty() ? null : last.getFirst();
            return new Conversation(p.id(), p.name(), p.active(), m == null ? null : m.getBody(), m == null ? null : m.getCreatedAt(),
                    messages.countBySenderIdAndRecipientIdAndReadAtIsNull(p.id(), me.id()));
        }).toList();
    }

    /** Oldest first, last {@value #PAGE} messages. */
    @Transactional(readOnly = true)
    public List<Message> thread(CurrentUser me, UUID partner) {
        partner(me, partner);
        List<Message> newestFirst = new ArrayList<>(messages.between(me.id(), partner, PageRequest.of(0, PAGE)));
        java.util.Collections.reverse(newestFirst);
        return newestFirst;
    }

    @Transactional
    public Message send(CurrentUser me, UUID partner, String body) {
        if (!partner(me, partner).active()) throw ApiErrors.conflict("This coaching has ended, so you can no longer send messages.");
        return messages.save(new Message(me.id(), partner, body.trim(), clock.instant()));
    }

    @Transactional
    public void markRead(CurrentUser me, UUID partner) {
        partner(me, partner);
        messages.markRead(partner, me.id(), clock.instant());
    }

    private Partner partner(CurrentUser me, UUID other) {
        return partners(me).stream().filter(p -> p.id().equals(other)).findFirst()
                .orElseThrow(() -> ApiErrors.notFound("Conversation"));
    }
}

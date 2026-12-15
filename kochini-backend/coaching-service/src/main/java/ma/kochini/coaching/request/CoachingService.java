package ma.kochini.coaching.request;

import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import ma.kochini.coaching.coach.CoachProfile;
import ma.kochini.coaching.coach.CoachProfileRepository;
import ma.kochini.coaching.request.CoachingRequest.Status;
import ma.kochini.common.security.CurrentUser;
import ma.kochini.common.web.ApiErrors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Request lifecycle: PENDING then ACCEPTED / DECLINED by the coach, or CANCELLED by the athlete; ACCEPTED can be ENDED. */
@Service
public class CoachingService {
    private final CoachingRequestRepository requests;
    private final CoachProfileRepository coaches;
    private final Clock clock;

    public CoachingService(CoachingRequestRepository requests, CoachProfileRepository coaches, Clock clock) {
        this.requests = requests;
        this.coaches = coaches;
        this.clock = clock;
    }

    @Transactional
    public CoachingRequest create(CurrentUser athlete, RequestDtos.NewRequest req) {
        if (athlete.id().equals(req.coachId())) throw ApiErrors.badRequest("You cannot coach yourself.");
        CoachProfile coach = coaches.findById(req.coachId()).orElseThrow(() -> ApiErrors.notFound("Coach"));
        if (!coach.isAcceptingClients()) throw ApiErrors.conflict(coach.getName() + " is not taking new clients right now.");
        if (requests.existsByAthleteIdAndCoachIdAndStatus(athlete.id(), coach.getUserId(), Status.PENDING)) {
            throw ApiErrors.conflict("You already sent a request to this coach.");
        }
        if (requests.findByAthleteIdAndStatus(athlete.id(), Status.ACCEPTED).filter(r -> r.getCoachId().equals(coach.getUserId())).isPresent()) {
            throw ApiErrors.conflict("This coach already coaches you.");
        }
        return requests.save(new CoachingRequest(athlete.id(), athlete.name(), coach.getUserId(), req.message().trim(), req.shareData(), clock.instant()));
    }

    @Transactional(readOnly = true)
    public List<CoachingRequest> mine(UUID athlete) {
        return requests.findByAthleteIdOrderByCreatedAtDesc(athlete);
    }

    @Transactional(readOnly = true)
    public List<CoachingRequest> incoming(UUID coach, Set<Status> statuses) {
        return requests.findByCoachIdAndStatusInOrderByCreatedAtDesc(coach, statuses);
    }

    /** Accepting ends the athlete's previous coaching, so an athlete always has at most one coach. */
    @Transactional
    public CoachingRequest accept(UUID coach, UUID requestId) {
        CoachingRequest r = pendingFor(coach, requestId);
        requests.findByAthleteIdAndStatus(r.getAthleteId(), Status.ACCEPTED).ifPresent(prev -> prev.decide(Status.ENDED, clock.instant()));
        r.decide(Status.ACCEPTED, clock.instant());
        return r;
    }

    @Transactional
    public CoachingRequest decline(UUID coach, UUID requestId) {
        CoachingRequest r = pendingFor(coach, requestId);
        r.decide(Status.DECLINED, clock.instant());
        return r;
    }

    @Transactional
    public CoachingRequest cancel(UUID athlete, UUID requestId) {
        CoachingRequest r = requests.findById(requestId).filter(x -> x.getAthleteId().equals(athlete))
                .orElseThrow(() -> ApiErrors.notFound("Request"));
        if (r.getStatus() == Status.PENDING) r.decide(Status.CANCELLED, clock.instant());
        else if (r.getStatus() == Status.ACCEPTED) r.decide(Status.ENDED, clock.instant());
        else throw ApiErrors.conflict("This request is already closed.");
        return r;
    }

    private CoachingRequest pendingFor(UUID coach, UUID requestId) {
        CoachingRequest r = requests.findById(requestId).filter(x -> x.getCoachId().equals(coach))
                .orElseThrow(() -> ApiErrors.notFound("Request"));
        if (r.getStatus() != Status.PENDING) throw ApiErrors.conflict("This request was already answered.");
        return r;
    }
}

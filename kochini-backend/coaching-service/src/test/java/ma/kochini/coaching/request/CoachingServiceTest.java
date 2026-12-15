package ma.kochini.coaching.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import ma.kochini.coaching.coach.CoachProfile;
import ma.kochini.coaching.coach.CoachProfileRepository;
import ma.kochini.coaching.request.CoachingRequest.Status;
import ma.kochini.coaching.request.RequestDtos.NewRequest;
import ma.kochini.common.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class CoachingServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-04T10:00:00Z");
    private static final CurrentUser SARA = new CurrentUser(UUID.randomUUID(), "sara@example.com", "Sara Bennani", "user");
    private static final UUID YOUSSEF = UUID.randomUUID();
    private static final UUID HIND = UUID.randomUUID();

    private CoachingRequestRepository requests;
    private CoachProfileRepository coaches;
    private CoachingService service;

    private static CoachProfile coach(UUID id, String name, boolean accepting) {
        CoachProfile c = new CoachProfile(id);
        c.setName(name);
        c.setSpecialty("Strength");
        c.setAcceptingClients(accepting);
        return c;
    }

    private static int status(Throwable t) {
        return ((ResponseStatusException) t).getStatusCode().value();
    }

    @BeforeEach
    void setUp() {
        requests = mock(CoachingRequestRepository.class);
        coaches = mock(CoachProfileRepository.class);
        when(requests.save(any())).thenAnswer(i -> i.getArgument(0));
        when(requests.findByAthleteIdAndStatus(any(), any())).thenReturn(Optional.empty());
        when(coaches.findById(YOUSSEF)).thenReturn(Optional.of(coach(YOUSSEF, "Youssef", true)));
        when(coaches.findById(HIND)).thenReturn(Optional.of(coach(HIND, "Hind", false)));
        service = new CoachingService(requests, coaches, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void athleteSendsAPendingRequestWithTheirName() {
        CoachingRequest r = service.create(SARA, new NewRequest(YOUSSEF, "  Lose 4 kg ", true));
        assertThat(r.getStatus()).isEqualTo(Status.PENDING);
        assertThat(r.getAthleteName()).isEqualTo("Sara Bennani");
        assertThat(r.getMessage()).isEqualTo("Lose 4 kg");
    }

    @Test
    void duplicatePendingRequestIsAConflict() {
        when(requests.existsByAthleteIdAndCoachIdAndStatus(SARA.id(), YOUSSEF, Status.PENDING)).thenReturn(true);
        assertThatThrownBy(() -> service.create(SARA, new NewRequest(YOUSSEF, "again", false)))
                .satisfies(t -> assertThat(status(t)).isEqualTo(409));
        verify(requests, never()).save(any());
    }

    @Test
    void coachWhoIsFullCannotBeRequested() {
        assertThatThrownBy(() -> service.create(SARA, new NewRequest(HIND, "hi", false)))
                .satisfies(t -> assertThat(status(t)).isEqualTo(409));
    }

    @Test
    void unknownCoachIsNotFound() {
        assertThatThrownBy(() -> service.create(SARA, new NewRequest(UUID.randomUUID(), "hi", false)))
                .satisfies(t -> assertThat(status(t)).isEqualTo(404));
    }

    @Test
    void acceptingEndsThePreviousCoaching() {
        CoachingRequest previous = new CoachingRequest(SARA.id(), "Sara", HIND, "old", true, NOW.minusSeconds(9999));
        previous.decide(Status.ACCEPTED, NOW.minusSeconds(9000));
        CoachingRequest pending = new CoachingRequest(SARA.id(), "Sara", YOUSSEF, "new", true, NOW.minusSeconds(60));
        when(requests.findById(pending.getId())).thenReturn(Optional.of(pending));
        when(requests.findByAthleteIdAndStatus(SARA.id(), Status.ACCEPTED)).thenReturn(Optional.of(previous));

        service.accept(YOUSSEF, pending.getId());

        assertThat(pending.getStatus()).isEqualTo(Status.ACCEPTED);
        assertThat(pending.getDecidedAt()).isEqualTo(NOW);
        assertThat(previous.getStatus()).isEqualTo(Status.ENDED);
    }

    @Test
    void anotherCoachCannotAnswerTheRequest() {
        CoachingRequest pending = new CoachingRequest(SARA.id(), "Sara", YOUSSEF, "new", true, NOW);
        when(requests.findById(pending.getId())).thenReturn(Optional.of(pending));
        assertThatThrownBy(() -> service.accept(HIND, pending.getId())).satisfies(t -> assertThat(status(t)).isEqualTo(404));
        assertThatThrownBy(() -> service.decline(HIND, pending.getId())).satisfies(t -> assertThat(status(t)).isEqualTo(404));
        assertThat(pending.getStatus()).isEqualTo(Status.PENDING);
    }

    @Test
    void answeredRequestCannotBeAnsweredAgain() {
        CoachingRequest r = new CoachingRequest(SARA.id(), "Sara", YOUSSEF, "x", true, NOW);
        r.decide(Status.DECLINED, NOW);
        when(requests.findById(r.getId())).thenReturn(Optional.of(r));
        assertThatThrownBy(() -> service.accept(YOUSSEF, r.getId())).satisfies(t -> assertThat(status(t)).isEqualTo(409));
    }

    @Test
    void athleteCancelsPendingOrEndsActiveCoaching() {
        CoachingRequest pending = new CoachingRequest(SARA.id(), "Sara", YOUSSEF, "x", true, NOW);
        CoachingRequest active = new CoachingRequest(SARA.id(), "Sara", HIND, "x", true, NOW);
        active.decide(Status.ACCEPTED, NOW);
        when(requests.findById(pending.getId())).thenReturn(Optional.of(pending));
        when(requests.findById(active.getId())).thenReturn(Optional.of(active));

        assertThat(service.cancel(SARA.id(), pending.getId()).getStatus()).isEqualTo(Status.CANCELLED);
        assertThat(service.cancel(SARA.id(), active.getId()).getStatus()).isEqualTo(Status.ENDED);
        assertThatThrownBy(() -> service.cancel(UUID.randomUUID(), pending.getId())).satisfies(t -> assertThat(status(t)).isEqualTo(404));
    }

    @Test
    void cannotRequestYourself() {
        CurrentUser coachAsUser = new CurrentUser(YOUSSEF, "y@example.com", "Youssef", "user");
        assertThatThrownBy(() -> service.create(coachAsUser, new NewRequest(YOUSSEF, "x", false)))
                .satisfies(t -> assertThat(status(t)).isEqualTo(400));
    }
}

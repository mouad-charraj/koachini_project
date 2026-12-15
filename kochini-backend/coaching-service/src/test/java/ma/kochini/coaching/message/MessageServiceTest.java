package ma.kochini.coaching.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import ma.kochini.coaching.coach.CoachProfile;
import ma.kochini.coaching.coach.CoachProfileRepository;
import ma.kochini.coaching.request.CoachingRequest;
import ma.kochini.coaching.request.CoachingRequest.Status;
import ma.kochini.coaching.request.CoachingRequestRepository;
import ma.kochini.common.security.CurrentUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class MessageServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-24T10:00:00Z");
    private static final CurrentUser SARA = new CurrentUser(UUID.randomUUID(), "sara@kochini.app", "Sara", "user");
    private static final CurrentUser COACH = new CurrentUser(UUID.randomUUID(), "youssef@kochini.app", "Youssef", "coach");
    private static final CurrentUser STRANGER = new CurrentUser(UUID.randomUUID(), "x@kochini.app", "X", "user");

    private MessageRepository messages;
    private CoachingRequestRepository requests;
    private MessageService service;
    private CoachingRequest relation;

    private static int status(Throwable t) {
        return ((ResponseStatusException) t).getStatusCode().value();
    }

    @BeforeEach
    void setUp() {
        messages = mock(MessageRepository.class);
        requests = mock(CoachingRequestRepository.class);
        CoachProfileRepository coaches = mock(CoachProfileRepository.class);
        CoachProfile profile = new CoachProfile(COACH.id());
        profile.setName("Youssef Amrani");
        when(coaches.findById(COACH.id())).thenReturn(Optional.of(profile));
        relation = new CoachingRequest(SARA.id(), "Sara Bennani", COACH.id(), "hi", true, NOW);
        relation.decide(Status.ACCEPTED, NOW);
        when(requests.findByAthleteIdAndStatusInOrderByCreatedAtDesc(any(), anyCollection())).thenReturn(List.of());
        when(requests.findByCoachIdAndStatusInOrderByCreatedAtDesc(any(), anyCollection())).thenReturn(List.of());
        when(requests.findByAthleteIdAndStatusInOrderByCreatedAtDesc(eq(SARA.id()), anyCollection())).thenReturn(List.of(relation));
        when(requests.findByCoachIdAndStatusInOrderByCreatedAtDesc(eq(COACH.id()), anyCollection())).thenReturn(List.of(relation));
        when(messages.save(any())).thenAnswer(i -> i.getArgument(0));
        service = new MessageService(messages, requests, coaches, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void athleteAndCoachSeeEachOther() {
        assertThat(service.partners(SARA)).singleElement().satisfies(p -> {
            assertThat(p.id()).isEqualTo(COACH.id());
            assertThat(p.name()).isEqualTo("Youssef Amrani");
        });
        assertThat(service.partners(COACH)).singleElement().satisfies(p -> assertThat(p.name()).isEqualTo("Sara Bennani"));
    }

    @Test
    void sendTrimsAndStores() {
        Message m = service.send(SARA, COACH.id(), "  Knees felt tight  ");
        assertThat(m.getBody()).isEqualTo("Knees felt tight");
        assertThat(m.getSenderId()).isEqualTo(SARA.id());
        assertThat(m.getRecipientId()).isEqualTo(COACH.id());
    }

    @Test
    void strangersCannotWriteOrRead() {
        assertThatThrownBy(() -> service.send(STRANGER, COACH.id(), "hi")).satisfies(t -> assertThat(status(t)).isEqualTo(404));
        assertThatThrownBy(() -> service.thread(STRANGER, SARA.id())).satisfies(t -> assertThat(status(t)).isEqualTo(404));
        verify(messages, never()).save(any());
    }

    @Test
    void endedCoachingIsReadOnly() {
        relation.decide(Status.ENDED, NOW);
        assertThat(service.thread(SARA, COACH.id())).isEmpty();
        assertThatThrownBy(() -> service.send(SARA, COACH.id(), "hi")).satisfies(t -> assertThat(status(t)).isEqualTo(409));
    }
}

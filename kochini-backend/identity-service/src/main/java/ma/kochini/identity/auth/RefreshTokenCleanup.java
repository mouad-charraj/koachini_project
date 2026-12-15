package ma.kochini.identity.auth;

import java.time.Clock;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Removes expired refresh tokens once an hour so the table does not grow forever. */
@Component
@EnableScheduling
class RefreshTokenCleanup {
    private final RefreshTokenRepository repo;
    private final Clock clock;

    RefreshTokenCleanup(RefreshTokenRepository repo, Clock clock) {
        this.repo = repo;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT5M")
    @Transactional
    public void purge() {
        repo.deleteExpired(clock.instant());
    }
}

package ma.kochini.identity.demo;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import ma.kochini.identity.user.Role;
import ma.kochini.identity.user.User;
import ma.kochini.identity.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Demo accounts for local runs and the CI smoke test (profile "demo", DEMO_PASSWORD=...).
 * The ids are fixed so coaching-service can seed matching coach profiles. Never enable in production.
 */
@Component
@ConditionalOnProperty(name = "kochini.demo.enabled", havingValue = "true")
class DemoUsers implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DemoUsers.class);

    record Demo(String id, String email, String name, Role role) {}

    static final List<Demo> ACCOUNTS = List.of(
            new Demo("00000000-0000-4000-8000-000000000001", "sara@kochini.app", "Sara Bennani", Role.USER),
            new Demo("00000000-0000-4000-8000-000000000101", "youssef@kochini.app", "Youssef Amrani", Role.COACH),
            new Demo("00000000-0000-4000-8000-000000000102", "hind@kochini.app", "Hind Berrada", Role.COACH),
            new Demo("00000000-0000-4000-8000-000000000103", "adam@kochini.app", "Adam Fassi", Role.COACH),
            new Demo("00000000-0000-4000-8000-000000000201", "admin@kochini.app", "Admin", Role.ADMIN));

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final Clock clock;
    private final String password;

    DemoUsers(UserRepository users, PasswordEncoder passwords, Clock clock, @Value("${kochini.demo.password:}") String password) {
        this.users = users;
        this.passwords = passwords;
        this.clock = clock;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (password.length() < 8) {
            log.warn("kochini.demo.enabled is true but DEMO_PASSWORD is missing or shorter than 8 characters: no demo accounts created.");
            return;
        }
        String hash = passwords.encode(password);
        for (Demo d : ACCOUNTS) {
            UUID id = UUID.fromString(d.id());
            User existing = users.findById(id).orElse(null);
            if (existing != null) { // created by an older version with another address: keep data, move the login
                if (!existing.getEmail().equals(d.email()) && !users.existsByEmail(d.email())) existing.setEmail(d.email());
                continue;
            }
            if (users.existsByEmail(d.email())) continue;
            User u = new User(id, d.email(), hash, d.name(), d.role(), clock.instant());
            u.setOnboarded(true);
            if (d.role() != Role.USER) u.setPlan(User.Plan.PREMIUM);
            users.save(u);
        }
        log.info("Demo accounts ready: {}", ACCOUNTS.stream().map(Demo::email).toList());
    }
}

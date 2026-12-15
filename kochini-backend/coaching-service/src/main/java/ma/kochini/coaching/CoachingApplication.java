package ma.kochini.coaching;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "ma.kochini")
public class CoachingApplication {
    public static void main(String[] args) {
        SpringApplication.run(CoachingApplication.class, args);
    }
}

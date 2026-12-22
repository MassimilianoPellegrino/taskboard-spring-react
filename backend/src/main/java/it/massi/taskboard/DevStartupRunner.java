package it.massi.taskboard;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import it.massi.taskboard.user.UserRepository;

/**
 * Logs a welcome message at startup, only with the {@code dev} profile.
 * <p>
 * It creates no example data: every project needs an owner, and an owner needs a password,
 * which must not be written in the code. The data is created through the API:
 * with the frontend, or with Swagger UI ({@code /swagger-ui.html}, dev profile only).
 */
@Component
@Profile("dev")
public class DevStartupRunner implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DevStartupRunner.class);

    private final UserRepository userRepository;
    private final String welcomeMessage;

    /**
     * Receives its dependencies from Spring.
     *
     * @param userRepository the user repository, to count the users
     * @param welcomeMessage the value of {@code taskboard.welcome-message} in the configuration
     */
    public DevStartupRunner(UserRepository userRepository,
                            @Value("${taskboard.welcome-message}") String welcomeMessage) {
        this.userRepository = userRepository;
        this.welcomeMessage = welcomeMessage;
    }

    /**
     * Called by Spring right after startup.
     *
     * @param args the command line arguments, not used
     */
    @Override
    public void run(String... args) {
        log.info(welcomeMessage);
        long users = userRepository.count();
        if (users == 0) {
            log.info("No users yet: register one from the frontend or from /swagger-ui.html");
        } else {
            log.info("{} registered users", users);
        }
    }
}

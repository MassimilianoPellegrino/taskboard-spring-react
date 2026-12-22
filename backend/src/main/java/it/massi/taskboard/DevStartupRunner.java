package it.massi.taskboard;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import it.massi.taskboard.user.UserRepository;

/**
 * Creates no example data: a project needs an owner, and an owner needs a password, which must not be in
 * the code.
 */
@Component
@Profile("dev")
public class DevStartupRunner implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DevStartupRunner.class);

    private final UserRepository userRepository;
    private final String welcomeMessage;

    public DevStartupRunner(UserRepository userRepository,
                            @Value("${taskboard.welcome-message}") String welcomeMessage) {
        this.userRepository = userRepository;
        this.welcomeMessage = welcomeMessage;
    }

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

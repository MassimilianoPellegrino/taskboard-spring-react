package it.massi.taskboard.security;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import it.massi.taskboard.user.UserRepository;

/**
 * The "archivist" of the login: Spring Security asks it for a user by username,
 * then compares the password itself with the {@code PasswordEncoder}.
 * <p>
 * Used only at login: the requests with an access token never read the users table.
 */
@Service
public class DatabaseUserDetailsService implements UserDetailsService {
    private final UserRepository userRepository;

    /**
     * Receives the repository from Spring.
     *
     * @param userRepository where the users are stored
     */
    public DatabaseUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Translates our {@code AppUser} into the {@link UserDetails} that Spring Security understands.
     *
     * @param username the username sent at login
     * @return the user with the password hash and the role ({@code ROLE_USER} or {@code ROLE_ADMIN})
     * @throws UsernameNotFoundException if no user has that name; the client gets the same 401
     *                                   as for a wrong password, so it cannot tell which usernames exist
     */
    @Override
    public UserDetails loadUserByUsername(String username) {
        return userRepository.findByUsername(username)
                .map(user -> User.withUsername(user.getUsername())
                        .password(user.getPasswordHash())
                        .roles(user.getRole().name())
                        .build())
                .orElseThrow(() -> new UsernameNotFoundException("User " + username + " not found"));
    }
}

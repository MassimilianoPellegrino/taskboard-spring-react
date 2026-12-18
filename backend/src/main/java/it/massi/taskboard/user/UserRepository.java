package it.massi.taskboard.user;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Stores and retrieves {@link AppUser} entities.
 */
public interface UserRepository extends JpaRepository<AppUser, Long> {

    /**
     * Finds a user by the name used to log in.
     *
     * @param username the username
     * @return the user, or an empty {@code Optional}
     */
    Optional<AppUser> findByUsername(String username);

    /**
     * Tells whether a username is already taken.
     *
     * @param username the username
     * @return {@code true} if a user with that name exists
     */
    boolean existsByUsername(String username);
}

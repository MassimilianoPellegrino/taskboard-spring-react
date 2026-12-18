package it.massi.taskboard.user;

import it.massi.taskboard.error.NotFoundException;

/**
 * Thrown when a user is requested by an id that does not exist, for example the id
 * of a valid access token whose user has been deleted in the meantime. It becomes a 404.
 */
public class UserNotFoundException extends NotFoundException {

    /**
     * Creates the exception with a message like {@code "User 99 not found"}.
     *
     * @param userId the id that was not found
     */
    public UserNotFoundException(Long userId) {
        super("User " + userId + " not found");
    }
}

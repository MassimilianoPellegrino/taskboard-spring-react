package it.massi.taskboard.auth;

/**
 * Thrown at registration when the username is already used. It becomes a 409 Conflict.
 */
public class UsernameTakenException extends RuntimeException {

    /**
     * Creates the exception for the given username.
     *
     * @param username the name that is already taken
     */
    public UsernameTakenException(String username) {
        super("Username '" + username + "' is already taken");
    }
}

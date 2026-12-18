package it.massi.taskboard.auth;

/**
 * The refresh token does not exist, is expired, revoked or already used. It becomes a 401.
 * <p>
 * Always the same message: the client must not learn which of the four it was.
 */
public class InvalidRefreshTokenException extends RuntimeException {

    /**
     * Creates the exception.
     */
    public InvalidRefreshTokenException() {
        super("Invalid refresh token");
    }
}

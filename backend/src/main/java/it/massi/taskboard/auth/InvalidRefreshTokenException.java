package it.massi.taskboard.auth;

/** Unknown, expired, revoked or already used: always the same message, so the client cannot tell which. */
public class InvalidRefreshTokenException extends RuntimeException {

    public InvalidRefreshTokenException() {
        super("Invalid refresh token");
    }
}

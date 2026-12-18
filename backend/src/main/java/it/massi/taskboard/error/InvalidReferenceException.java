package it.massi.taskboard.error;

/**
 * Thrown when the body of a request points to something that does not exist,
 * for example a task created with {@code "projectId": 99}.
 * <p>
 * It is not a {@link NotFoundException}: the URL is fine, it is the content of the
 * request that makes no sense. {@link GlobalExceptionHandler} answers 422 Unprocessable Content.
 */
public class InvalidReferenceException extends RuntimeException {

    /**
     * Creates the exception with the message that will reach the client as {@code detail}.
     *
     * @param message what the request points to, for example {@code "Project 99 does not exist"}
     */
    public InvalidReferenceException(String message) {
        super(message);
    }
}

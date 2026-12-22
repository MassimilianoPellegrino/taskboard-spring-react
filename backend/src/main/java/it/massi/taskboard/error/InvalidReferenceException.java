package it.massi.taskboard.error;

/**
 * The body of a request points to something that does not exist, for example a task with an unknown
 * {@code projectId}. It is not a {@link NotFoundException}: the URL is fine, so the answer is 422 and not
 * 404.
 */
public class InvalidReferenceException extends RuntimeException {

    public InvalidReferenceException(String message) {
        super(message);
    }
}

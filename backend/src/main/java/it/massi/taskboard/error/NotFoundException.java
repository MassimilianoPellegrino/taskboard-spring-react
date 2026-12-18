package it.massi.taskboard.error;

/**
 * The parent of every "the resource in the URL does not exist" exception.
 * <p>
 * {@link GlobalExceptionHandler} has one handler for this class, so every child
 * (tasks, projects, and any future one) becomes a 404 without writing anything else.
 * It is {@code abstract}: nobody throws a generic "not found", only a specific one.
 */
public abstract class NotFoundException extends RuntimeException {

    /**
     * Creates the exception with the message that will reach the client as {@code detail}.
     *
     * @param message what was not found, for example {@code "Task 99 not found"}
     */
    protected NotFoundException(String message) {
        super(message);
    }
}

package it.massi.taskboard.error;

/**
 * Thrown when a client asks to sort by a field that is not allowed,
 * for example {@code ?sort=password}. {@link GlobalExceptionHandler} answers 400.
 * <p>
 * It replaces the {@code IllegalArgumentException} used before: that one can come
 * from anywhere (even from a bug in our code), so turning it into a 400 would blame
 * the client for our mistakes.
 */
public class InvalidSortException extends RuntimeException {

    /**
     * Creates the exception for a field that cannot be used to sort.
     *
     * @param field the field the client asked for
     */
    public InvalidSortException(String field) {
        super("Cannot sort by '" + field + "'");
    }
}

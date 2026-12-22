package it.massi.taskboard.error;

/**
 * A type of its own, and not an {@code IllegalArgumentException}: that one can also come from a bug, which
 * must not become a 400.
 */
public class InvalidSortException extends RuntimeException {

    public InvalidSortException(String field) {
        super("Cannot sort by '" + field + "'");
    }
}

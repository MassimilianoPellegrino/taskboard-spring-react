package it.massi.taskboard.error;

/** The resource in the URL does not exist: every subclass becomes a 404. */
public abstract class NotFoundException extends RuntimeException {

    protected NotFoundException(String message) {
        super(message);
    }
}

package it.massi.taskboard.task;

import it.massi.taskboard.error.NotFoundException;

/**
 * Thrown when a task is requested by an id that does not exist.
 * <p>
 * It is a {@link NotFoundException}, so the global handler turns it into a 404.
 */
public class TaskNotFoundException extends NotFoundException {
    private final Long taskId;

    /**
     * Creates the exception with a message like {@code "Task 99 not found"}.
     *
     * @param taskId the id that was not found
     */
    public TaskNotFoundException(Long taskId) {
        super("Task " + taskId + " not found");
        this.taskId = taskId;
    }

    /**
     * Returns the id that was not found.
     *
     * @return the missing id
     */
    public Long getTaskId() {
        return taskId;
    }
}

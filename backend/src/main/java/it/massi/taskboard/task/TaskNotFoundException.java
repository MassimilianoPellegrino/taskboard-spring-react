package it.massi.taskboard.task;

import it.massi.taskboard.error.NotFoundException;

public class TaskNotFoundException extends NotFoundException {
    private final Long taskId;

    public TaskNotFoundException(Long taskId) {
        super("Task " + taskId + " not found");
        this.taskId = taskId;
    }

    public Long getTaskId() {
        return taskId;
    }
}

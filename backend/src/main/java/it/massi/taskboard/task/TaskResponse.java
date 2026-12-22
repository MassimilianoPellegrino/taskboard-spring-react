package it.massi.taskboard.task;

import it.massi.taskboard.project.ProjectResponse;

/**
 * Only these fields go into the JSON: a new field of the entity stays out of the API until it is added
 * here.
 */
public record TaskResponse(Long id, String title, boolean completed, ProjectResponse project) {

    /** Reads the name of the project: the transaction must be open, or the project already loaded. */
    public static TaskResponse from(Task task) {
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.isCompleted(),
                ProjectResponse.from(task.getProject()));
    }
}

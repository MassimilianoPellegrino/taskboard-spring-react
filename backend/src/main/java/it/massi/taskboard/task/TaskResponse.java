package it.massi.taskboard.task;

import it.massi.taskboard.project.ProjectResponse;

/**
 * How a task is shown to the clients of the API (the "menu", while {@link Task} is the "recipe").
 * <p>
 * Only the fields listed here go into the JSON: a new field in the entity does not
 * appear in the API until someone adds it here on purpose.
 *
 * @param id        the id of the task
 * @param title     the title
 * @param completed whether it is completed
 * @param project   the project it belongs to
 */
public record TaskResponse(Long id, String title, boolean completed, ProjectResponse project) {

    /**
     * Converts an entity into its API form.
     * <p>
     * It reads the name of the project, so it must be called while the transaction is
     * still open (in the service), or on a task loaded together with its project.
     *
     * @param task the entity to convert
     * @return the response with the same data
     */
    public static TaskResponse from(Task task) {
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.isCompleted(),
                ProjectResponse.from(task.getProject()));
    }
}

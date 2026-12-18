package it.massi.taskboard.task;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * The JSON body of {@code POST /api/tasks}, for example {@code {"title": "Pack boxes", "projectId": 1}}.
 * <p>
 * The annotations are checked by {@code @Valid} in the controller, before the method runs.
 *
 * @param title     the title of the task to create: required, at most 200 characters
 *                  (the size of the {@code title} column)
 * @param projectId the id of the project it belongs to: required, and the project must be
 *                  one of the user's
 */
public record CreateTaskRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 200, message = "Title must be at most 200 characters")
        String title,

        @NotNull(message = "Project id is required")
        @Positive(message = "Project id must be a positive number")
        Long projectId) {
}

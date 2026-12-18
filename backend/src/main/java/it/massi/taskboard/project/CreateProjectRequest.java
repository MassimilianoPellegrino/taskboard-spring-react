package it.massi.taskboard.project;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * The JSON body of {@code POST /api/projects}, for example {@code {"name": "Moving house"}}.
 *
 * @param name the name of the project to create: required, at most 100 characters
 *             (the size of the {@code name} column)
 */
public record CreateProjectRequest(
        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name must be at most 100 characters")
        String name) {
}

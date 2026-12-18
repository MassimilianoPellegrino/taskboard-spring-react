package it.massi.taskboard.project;

/**
 * How a project is shown to the clients of the API.
 *
 * @param id   the id of the project
 * @param name the name
 */
public record ProjectResponse(Long id, String name) {

    /**
     * Converts an entity into its API form.
     *
     * @param project the entity to convert
     * @return the response with the same data
     */
    public static ProjectResponse from(Project project) {
        return new ProjectResponse(project.getId(), project.getName());
    }
}

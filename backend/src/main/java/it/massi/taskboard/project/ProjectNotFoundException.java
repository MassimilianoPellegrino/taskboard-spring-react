package it.massi.taskboard.project;

import it.massi.taskboard.error.NotFoundException;

/**
 * Thrown when a project is requested, in the URL, by an id that does not exist.
 * <p>
 * It is a {@link NotFoundException}, so the global handler turns it into a 404.
 * When the id comes from the body of a request, the service throws
 * {@link it.massi.taskboard.error.InvalidReferenceException} instead (422).
 */
public class ProjectNotFoundException extends NotFoundException {
    private final Long projectId;

    /**
     * Creates the exception with a message like {@code "Project 99 not found"}.
     *
     * @param projectId the id that was not found
     */
    public ProjectNotFoundException(Long projectId) {
        super("Project " + projectId + " not found");
        this.projectId = projectId;
    }

    /**
     * Returns the id that was not found.
     *
     * @return the missing id
     */
    public Long getProjectId() {
        return projectId;
    }
}

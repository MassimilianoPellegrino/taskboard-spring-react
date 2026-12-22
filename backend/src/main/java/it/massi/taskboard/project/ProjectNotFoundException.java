package it.massi.taskboard.project;

import it.massi.taskboard.error.NotFoundException;

/**
 * For an id in the URL (404). An unknown id in the body of a request is an
 * {@link it.massi.taskboard.error.InvalidReferenceException} (422).
 */
public class ProjectNotFoundException extends NotFoundException {
    private final Long projectId;

    public ProjectNotFoundException(Long projectId) {
        super("Project " + projectId + " not found");
        this.projectId = projectId;
    }

    public Long getProjectId() {
        return projectId;
    }
}

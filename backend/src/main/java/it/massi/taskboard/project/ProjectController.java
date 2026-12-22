package it.massi.taskboard.project;

import java.net.URI;
import java.util.List;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.responses.ApiResponse;
import it.massi.taskboard.security.CurrentUserId;
import it.massi.taskboard.task.TaskResponse;
import it.massi.taskboard.task.TaskService;
import jakarta.validation.Valid;

/**
 * The REST API for projects, under {@code /api/projects}.
 * <p>
 * No try/catch: errors are turned into responses by {@code GlobalExceptionHandler}.
 * <p>
 * Every method receives the id of the user from the access token ({@link CurrentUserId}):
 * a user sees, creates and deletes only their own projects.
 */
@RestController
@RequestMapping("/api/projects")
public class ProjectController {
    private final ProjectService projectService;
    private final TaskService taskService;

    /**
     * Receives the services from Spring.
     *
     * @param projectService the project service bean
     * @param taskService    the task service bean, for the tasks of a project
     */
    public ProjectController(ProjectService projectService, TaskService taskService) {
        this.projectService = projectService;
        this.taskService = taskService;
    }

    /**
     * {@code GET /api/projects}.
     *
     * @param userId the user of the access token
     * @return 200 with the projects of the user
     */
    @GetMapping
    public List<ProjectResponse> findAll(@CurrentUserId Long userId) {
        return projectService.findAll(userId);
    }

    /**
     * {@code GET /api/projects/{id}}.
     *
     * @param id     the id of the project
     * @param userId the user of the access token
     * @return 200 with the project (404 if it does not exist or belongs to someone else)
     */
    @GetMapping("/{id}")
    public ProjectResponse findById(@PathVariable Long id, @CurrentUserId Long userId) {
        return projectService.findById(id, userId);
    }

    /**
     * {@code POST /api/projects} with a body like {@code {"name": "Moving house"}}.
     *
     * @param request the JSON body, checked by {@code @Valid}; it has no owner field
     * @param userId  the user of the access token: the owner of the new project
     * @return 201 with the new project and its address in the {@code Location} header
     *         (400 if the body is not valid)
     */
    @ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ProjectResponse> create(@Valid @RequestBody CreateProjectRequest request,
                                                  @CurrentUserId Long userId) {
        ProjectResponse created = projectService.create(request.name(), userId);
        URI location = URI.create("/api/projects/" + created.id());
        return ResponseEntity.created(location).body(created);
    }

    /**
     * {@code DELETE /api/projects/{id}}: deletes a project and all its tasks.
     *
     * @param id     the id of the project
     * @param userId the user of the access token
     * @return 204 without a body (404 if the project does not exist or belongs to someone else)
     */
    @ApiResponse(responseCode = "204", description = "Deleted")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @CurrentUserId Long userId) {
        projectService.deleteById(id, userId);
        return ResponseEntity.noContent().build();
    }

    /**
     * {@code GET /api/projects/{id}/tasks}: the tasks of a project, one page at a time.
     *
     * @param id       the id of the project
     * @param pageable the page asked by the client ({@code ?page=0&size=10&sort=title,asc})
     * @param userId   the user of the access token
     * @return 200 with the page of tasks (404 if the project does not exist or belongs to someone else,
     *         400 if the sort field is not allowed)
     */
    @GetMapping("/{id}/tasks")
    public PagedModel<TaskResponse> findTasks(@PathVariable Long id,
                                              @ParameterObject @PageableDefault(sort = "id") Pageable pageable,
                                              @CurrentUserId Long userId) {
        return new PagedModel<>(taskService.findByProject(id, userId, pageable));
    }
}

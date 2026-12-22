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

@RestController
@RequestMapping("/api/projects")
public class ProjectController {
    private final ProjectService projectService;
    private final TaskService taskService;

    public ProjectController(ProjectService projectService, TaskService taskService) {
        this.projectService = projectService;
        this.taskService = taskService;
    }

    @GetMapping
    public List<ProjectResponse> findAll(@CurrentUserId Long userId) {
        return projectService.findAll(userId);
    }

    @GetMapping("/{id}")
    public ProjectResponse findById(@PathVariable Long id, @CurrentUserId Long userId) {
        return projectService.findById(id, userId);
    }

    @ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<ProjectResponse> create(@Valid @RequestBody CreateProjectRequest request,
                                                  @CurrentUserId Long userId) {
        ProjectResponse created = projectService.create(request.name(), userId);
        URI location = URI.create("/api/projects/" + created.id());
        return ResponseEntity.created(location).body(created);
    }

    /** Deletes the project and all its tasks. */
    @ApiResponse(responseCode = "204", description = "Deleted")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @CurrentUserId Long userId) {
        projectService.deleteById(id, userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/tasks")
    public PagedModel<TaskResponse> findTasks(@PathVariable Long id,
                                              @ParameterObject @PageableDefault(sort = "id") Pageable pageable,
                                              @CurrentUserId Long userId) {
        return new PagedModel<>(taskService.findByProject(id, userId, pageable));
    }
}

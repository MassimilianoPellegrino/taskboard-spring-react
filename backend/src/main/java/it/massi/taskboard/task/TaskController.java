package it.massi.taskboard.task;

import java.net.URI;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.responses.ApiResponse;
import it.massi.taskboard.security.CurrentUserId;
import jakarta.validation.Valid;

/**
 * The REST API for tasks, under {@code /api/tasks}.
 * <p>
 * It only translates between HTTP and the {@link TaskService}: no try/catch here.
 * The exceptions thrown by the service leave this class and are turned into
 * error responses by {@code GlobalExceptionHandler}.
 * <p>
 * Every method receives the id of the user from the access token ({@link CurrentUserId}):
 * a user sees and changes only the tasks of their own projects.
 */
@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    private final TaskService service;

    /**
     * Receives the service from Spring.
     *
     * @param service the task service bean
     */
    public TaskController(TaskService service) {
        this.service = service;
    }

    /**
     * {@code GET /api/tasks}, one page at a time, optionally filtered with {@code ?completed=true|false}.
     * <p>
     * Spring builds the {@link Pageable} from {@code ?page=0&size=10&sort=title,asc}.
     * Without them: page 0, 10 tasks, ordered by id.
     *
     * @param completed the state to filter by; all tasks if missing
     * @param pageable  the page asked by the client
     * @param userId    the user of the access token
     * @return 200 with the page of the user's tasks (400 if the sort field is not allowed)
     */
    @GetMapping
    public PagedModel<TaskResponse> findAll(
            @RequestParam(required = false) Boolean completed,
            @ParameterObject @PageableDefault(sort = "id") Pageable pageable,
            @CurrentUserId Long userId) {
        return new PagedModel<>(service.findAll(userId, completed, pageable));
    }

    /**
     * {@code GET /api/tasks/{id}}.
     *
     * @param id     the id of the task
     * @param userId the user of the access token
     * @return 200 with the task (404 if it does not exist or belongs to someone else)
     */
    @GetMapping("/{id}")
    public TaskResponse findById(@PathVariable Long id, @CurrentUserId Long userId) {
        return service.findById(id, userId);
    }

    /**
     * {@code POST /api/tasks} with a body like {@code {"title": "Buy milk", "projectId": 1}}.
     * <p>
     * {@code @Valid} checks the annotations of {@link CreateTaskRequest} before this method runs:
     * if they fail, the method is never called and the client gets a 400 with the list of errors.
     *
     * @param request the JSON body; {@code projectId} is required
     * @param userId  the user of the access token
     * @return 201 with the new task and its address in the {@code Location} header
     *         (400 if the body is not valid, 422 if the project is not one of the user's)
     */
    @ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<TaskResponse> create(@Valid @RequestBody CreateTaskRequest request,
                                               @CurrentUserId Long userId) {
        TaskResponse created = service.create(request.title(), request.projectId(), userId);
        URI location = URI.create("/api/tasks/" + created.id());
        return ResponseEntity.created(location).body(created);
    }

    /**
     * {@code POST /api/tasks/{id}/complete}: marks the task as completed.
     *
     * @param id     the id of the task
     * @param userId the user of the access token
     * @return 200 with the completed task (404 if it does not exist or belongs to someone else)
     */
    @PostMapping("/{id}/complete")
    public TaskResponse complete(@PathVariable Long id, @CurrentUserId Long userId) {
        return service.complete(id, userId);
    }

    /**
     * {@code DELETE /api/tasks/{id}}.
     *
     * @param id     the id of the task
     * @param userId the user of the access token
     * @return 204 if it was deleted (404 if it does not exist or belongs to someone else)
     */
    @ApiResponse(responseCode = "204", description = "Deleted")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @CurrentUserId Long userId) {
        service.deleteById(id, userId);
        return ResponseEntity.noContent().build();
    }
}

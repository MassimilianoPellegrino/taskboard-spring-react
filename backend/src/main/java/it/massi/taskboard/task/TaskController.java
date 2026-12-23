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

@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    private final TaskService service;

    public TaskController(TaskService service) {
        this.service = service;
    }

    @GetMapping
    public PagedModel<TaskResponse> findAll(
            @RequestParam(required = false) Boolean completed,
            @ParameterObject @PageableDefault(sort = "id") Pageable pageable,
            @CurrentUserId Long userId) {
        return new PagedModel<>(service.findAll(userId, completed, pageable));
    }

    @GetMapping("/{id}")
    public TaskResponse findById(@PathVariable Long id, @CurrentUserId Long userId) {
        return service.findById(id, userId);
    }

    @ApiResponse(responseCode = "201", description = "Created")
    @PostMapping
    public ResponseEntity<TaskResponse> create(@Valid @RequestBody CreateTaskRequest request,
                                               @CurrentUserId Long userId) {
        TaskResponse created = service.create(request.title(), request.projectId(), userId);
        URI location = URI.create("/api/tasks/" + created.id());
        return ResponseEntity.created(location).body(created);
    }

    @PostMapping("/{id}/complete")
    public TaskResponse complete(@PathVariable Long id, @CurrentUserId Long userId) {
        return service.complete(id, userId);
    }

    @PostMapping("/{id}/reopen")
    public TaskResponse reopen(@PathVariable Long id, @CurrentUserId Long userId) {
        return service.reopen(id, userId);
    }

    @ApiResponse(responseCode = "204", description = "Deleted")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @CurrentUserId Long userId) {
        service.deleteById(id, userId);
        return ResponseEntity.noContent().build();
    }
}

package it.massi.taskboard.task;

import java.util.Set;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.massi.taskboard.error.InvalidReferenceException;
import it.massi.taskboard.error.InvalidSortException;
import it.massi.taskboard.project.Project;
import it.massi.taskboard.project.ProjectNotFoundException;
import it.massi.taskboard.project.ProjectRepository;

/**
 * Every method works for one user: a task of someone else is treated like one that does not exist, so
 * nobody can find out which ids belong to other users.
 * <p>
 * The conversion to {@link TaskResponse} happens here, while the transaction is still open.
 */
@Service
@Transactional(readOnly = true)
public class TaskService {

    private static final Set<String> SORTABLE_FIELDS = Set.of("id", "title", "completed");

    private final TaskRepository repository;
    private final ProjectRepository projectRepository;

    public TaskService(TaskRepository repository, ProjectRepository projectRepository) {
        this.repository = repository;
        this.projectRepository = projectRepository;
    }

    @Transactional
    public TaskResponse create(String title, Long projectId, Long ownerId) {
        // the id comes from the body: the request itself is wrong, so it is a 422 and not a 404
        Project project = projectRepository.findByIdAndOwnerId(projectId, ownerId)
                .orElseThrow(() -> new InvalidReferenceException("Project " + projectId + " does not exist"));
        return TaskResponse.from(repository.save(new Task(title, project)));
    }

    public Page<TaskResponse> findAll(Long ownerId, Boolean completed, Pageable pageable) {
        Pageable safe = withSafeSort(pageable);
        Page<Task> page = completed == null
                ? repository.findByProjectOwnerId(ownerId, safe)
                : repository.findByProjectOwnerIdAndCompleted(ownerId, completed, safe);
        return page.map(TaskResponse::from);
    }

    public Page<TaskResponse> findByProject(Long projectId, Long ownerId, Pageable pageable) {
        if (!projectRepository.existsByIdAndOwnerId(projectId, ownerId)) {
            throw new ProjectNotFoundException(projectId);
        }
        return repository.findByProjectIdAndProjectOwnerId(projectId, ownerId, withSafeSort(pageable))
                .map(TaskResponse::from);
    }

    public TaskResponse findById(Long id, Long ownerId) {
        return repository.findByIdAndProjectOwnerId(id, ownerId)
                .map(TaskResponse::from)
                .orElseThrow(() -> new TaskNotFoundException(id));
    }

    @Transactional
    public void deleteById(Long id, Long ownerId) {
        // deleteById does not say whether something was deleted
        if (!repository.existsByIdAndProjectOwnerId(id, ownerId)) {
            throw new TaskNotFoundException(id);
        }
        repository.deleteById(id);
    }

    @Transactional
    public TaskResponse complete(Long id, Long ownerId) {
        Task task = repository.findByIdAndProjectOwnerId(id, ownerId)
                .orElseThrow(() -> new TaskNotFoundException(id));
        task.complete();
        return TaskResponse.from(task);
    }

    @Transactional
    public TaskResponse reopen(Long id, Long ownerId) {
        Task task = repository.findByIdAndProjectOwnerId(id, ownerId)
                .orElseThrow(() -> new TaskNotFoundException(id));
        task.reopen();
        return TaskResponse.from(task);
    }

    /**
     * Allows only {@link #SORTABLE_FIELDS}, and always adds the id at the end: with ties the order could
     * change from one query to the next, and a task could appear on two pages or on none.
     */
    private Pageable withSafeSort(Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!SORTABLE_FIELDS.contains(order.getProperty())) {
                throw new InvalidSortException(order.getProperty());
            }
        }
        Sort sort = pageable.getSort();
        if (sort.getOrderFor("id") == null) {
            sort = sort.and(Sort.by("id"));
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort);
    }
}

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
 * The business logic for tasks: creating, reading, completing and deleting them.
 * <p>
 * Every method works for one user, {@code ownerId}, the id from the access token:
 * a task of someone else is treated exactly like a task that does not exist (404),
 * so nobody can find out which ids belong to other users.
 * <p>
 * Every public method runs in a transaction. By default it is read-only
 * (the annotation on the class); the methods that write override it with
 * their own {@link Transactional}.
 * <p>
 * The methods return {@link TaskResponse}, never the entity: the conversion happens here,
 * while the transaction is still open, so reading the project is always safe.
 * When something is wrong they throw an exception that says <em>what</em> went wrong;
 * how to say it in HTTP is decided by {@code GlobalExceptionHandler}.
 */
@Service
@Transactional(readOnly = true)
public class TaskService {

    /** The only fields a client may sort by: the names of the fields of {@link Task}. */
    private static final Set<String> SORTABLE_FIELDS = Set.of("id", "title", "completed");

    private final TaskRepository repository;
    private final ProjectRepository projectRepository;

    /**
     * Creates the service on top of the given repositories.
     *
     * @param repository        where the tasks are stored
     * @param projectRepository where the projects are stored, to link a task to its project
     */
    public TaskService(TaskRepository repository, ProjectRepository projectRepository) {
        this.repository = repository;
        this.projectRepository = projectRepository;
    }

    /**
     * Creates a new task inside one of the user's projects, and saves it.
     *
     * @param title     the text that describes the task
     * @param projectId the id of the project
     * @param ownerId   the id of the user
     * @return the saved task, with its id assigned
     * @throws InvalidReferenceException if no project of the user has that id
     * @throws IllegalArgumentException  if the title is {@code null}, empty or only spaces
     *                                   (the request validation should have stopped it before)
     */
    @Transactional
    public TaskResponse create(String title, Long projectId, Long ownerId) {
        // the id comes from the body of the request: not a 404, the request itself is wrong.
        // Someone else's project gets the same message as one that does not exist.
        Project project = projectRepository.findByIdAndOwnerId(projectId, ownerId)
                .orElseThrow(() -> new InvalidReferenceException("Project " + projectId + " does not exist"));
        return TaskResponse.from(repository.save(new Task(title, project)));
    }

    /**
     * Returns one page of the user's tasks, optionally only those with the given state.
     *
     * @param ownerId   the id of the user
     * @param completed {@code true} for completed tasks only, {@code false} for the ones still to do,
     *                  {@code null} for all of them
     * @param pageable  which page, how big, and the order
     * @return the requested page
     * @throws InvalidSortException if the order uses a field that cannot be sorted by
     */
    public Page<TaskResponse> findAll(Long ownerId, Boolean completed, Pageable pageable) {
        Pageable safe = withSafeSort(pageable);
        Page<Task> page = completed == null
                ? repository.findByProjectOwnerId(ownerId, safe)
                : repository.findByProjectOwnerIdAndCompleted(ownerId, completed, safe);
        // Page.map converts the content and keeps the page information
        return page.map(TaskResponse::from);
    }

    /**
     * Returns one page of the tasks of a project.
     *
     * @param projectId the id of the project
     * @param ownerId   the id of the user
     * @param pageable  which page, how big, and the order
     * @return the requested page; empty if the project has no tasks
     * @throws ProjectNotFoundException if no project of the user has that id
     * @throws InvalidSortException     if the order uses a field that cannot be sorted by
     */
    public Page<TaskResponse> findByProject(Long projectId, Long ownerId, Pageable pageable) {
        if (!projectRepository.existsByIdAndOwnerId(projectId, ownerId)) {
            // here the id is in the URL: a real 404, also for someone else's project
            throw new ProjectNotFoundException(projectId);
        }
        return repository.findByProjectIdAndProjectOwnerId(projectId, ownerId, withSafeSort(pageable))
                .map(TaskResponse::from);
    }

    /**
     * Returns a task of the user.
     *
     * @param id      the id of the task to find
     * @param ownerId the id of the user
     * @return the task
     * @throws TaskNotFoundException if no task of the user has that id
     */
    public TaskResponse findById(Long id, Long ownerId) {
        return repository.findByIdAndProjectOwnerId(id, ownerId)
                .map(TaskResponse::from)
                .orElseThrow(() -> new TaskNotFoundException(id));
    }

    /**
     * Deletes a task of the user.
     *
     * @param id      the id of the task to delete
     * @param ownerId the id of the user
     * @throws TaskNotFoundException if no task of the user has that id
     */
    @Transactional
    public void deleteById(Long id, Long ownerId) {
        // JpaRepository.deleteById returns void: it does not say whether something was deleted.
        if (!repository.existsByIdAndProjectOwnerId(id, ownerId)) {
            throw new TaskNotFoundException(id);
        }
        repository.deleteById(id);
    }

    /**
     * Marks a task of the user as completed.
     * <p>
     * There is no {@code save}: the task was loaded inside this transaction, so Hibernate
     * notices that it changed (dirty checking) and writes the UPDATE at commit.
     *
     * @param id      the id of the task to complete
     * @param ownerId the id of the user
     * @return the completed task
     * @throws TaskNotFoundException if no task of the user has that id
     */
    @Transactional
    public TaskResponse complete(Long id, Long ownerId) {
        Task task = repository.findByIdAndProjectOwnerId(id, ownerId)
                .orElseThrow(() -> new TaskNotFoundException(id));
        task.complete();
        return TaskResponse.from(task);
    }

    /**
     * Checks the order asked by the client and makes it stable.
     * <ul>
     *   <li>Only the fields in {@link #SORTABLE_FIELDS} are allowed: the client must not be able
     *       to sort by any field it likes.</li>
     *   <li>{@code id} is always added at the end, unless already there: with ties
     *       (many tasks with the same title) the order would change from one query to the next,
     *       and a task could appear on two pages or on none.</li>
     * </ul>
     *
     * @param pageable the page asked by the client
     * @return the same page and size, with the checked and completed order
     * @throws InvalidSortException if the order uses a field that is not allowed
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

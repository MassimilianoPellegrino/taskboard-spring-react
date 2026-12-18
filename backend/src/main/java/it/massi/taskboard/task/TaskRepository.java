package it.massi.taskboard.task;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Stores and retrieves {@link Task} entities in the database.
 * <p>
 * It is only an interface: Spring Data JPA writes the implementation at startup.
 * The basic methods (save, findById, deleteById, count...) come from {@link JpaRepository};
 * the ones below are generated from their names.
 * <p>
 * A task has no owner of its own: the reads for the API filter by the owner of its project.
 * {@code ProjectOwnerId} is read as {@code project.owner.id}: {@code Task} has no property
 * {@code projectOwnerId} nor {@code projectOwner}, so Spring Data goes inside {@code project},
 * then inside {@code owner}. If one of those properties is ever added (a field or a getter),
 * Spring Data would use it instead: then write {@code Project_Owner_Id}, where the underscores
 * force the path.
 * <p>
 * The methods that feed {@link TaskResponse} load the project in the same query
 * ({@link EntityGraph}): the response shows the project name, and without it
 * every task of a page would cost one more query (N+1).
 */
public interface TaskRepository extends JpaRepository<Task, Long> {

    /**
     * Finds a task, only if its project belongs to the given user.
     *
     * @param id      the id of the task
     * @param ownerId the id of the user
     * @return the task with its project, or an empty {@code Optional} if it does not exist
     *         or is someone else's
     */
    @EntityGraph(attributePaths = "project")
    Optional<Task> findByIdAndProjectOwnerId(Long id, Long ownerId);

    /**
     * Returns one page of the tasks of a user, across all their projects.
     *
     * @param ownerId  the id of the user
     * @param pageable which page, how big, and the order
     * @return the requested page
     */
    @EntityGraph(attributePaths = "project")
    Page<Task> findByProjectOwnerId(Long ownerId, Pageable pageable);

    /**
     * Returns one page of the tasks of a user with the given state.
     *
     * @param ownerId   the id of the user
     * @param completed the state to filter by
     * @param pageable  which page, how big, and the order
     * @return the requested page
     */
    @EntityGraph(attributePaths = "project")
    Page<Task> findByProjectOwnerIdAndCompleted(Long ownerId, boolean completed, Pageable pageable);

    /**
     * Returns one page of the tasks of a project, also checking its owner.
     *
     * @param projectId the id of the project
     * @param ownerId   the id of the owner of the project
     * @param pageable  which page, how big, and the order
     * @return the requested page
     */
    @EntityGraph(attributePaths = "project")
    Page<Task> findByProjectIdAndProjectOwnerId(Long projectId, Long ownerId, Pageable pageable);

    /**
     * Tells whether a task exists and its project belongs to the given user.
     *
     * @param id      the id of the task
     * @param ownerId the id of the user
     * @return {@code true} only if both are true
     */
    boolean existsByIdAndProjectOwnerId(Long id, Long ownerId);
}

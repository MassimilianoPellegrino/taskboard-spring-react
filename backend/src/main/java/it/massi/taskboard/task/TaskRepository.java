package it.massi.taskboard.task;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * The reads filter by the owner of the project, because a task has no owner of its own.
 * <p>
 * They load the project in the same query ({@link EntityGraph}): the response shows its name, and without
 * it every task of a page would cost one more query (N+1).
 */
public interface TaskRepository extends JpaRepository<Task, Long> {

    @EntityGraph(attributePaths = "project")
    Optional<Task> findByIdAndProjectOwnerId(Long id, Long ownerId);

    @EntityGraph(attributePaths = "project")
    Page<Task> findByProjectOwnerId(Long ownerId, Pageable pageable);

    @EntityGraph(attributePaths = "project")
    Page<Task> findByProjectOwnerIdAndCompleted(Long ownerId, boolean completed, Pageable pageable);

    @EntityGraph(attributePaths = "project")
    Page<Task> findByProjectIdAndProjectOwnerId(Long projectId, Long ownerId, Pageable pageable);

    boolean existsByIdAndProjectOwnerId(Long id, Long ownerId);
}

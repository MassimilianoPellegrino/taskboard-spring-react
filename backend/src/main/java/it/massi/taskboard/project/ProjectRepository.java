package it.massi.taskboard.project;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Stores and retrieves {@link Project} entities.
 * <p>
 * Every read that comes from the API filters by owner: "the project 5 of user 1".
 * So "it does not exist" and "it is someone else's" are the same empty result, and the same 404:
 * nobody can find out which ids belong to other users.
 * {@code OwnerId} is read as {@code owner.id}, because {@code Project} has no {@code ownerId} property.
 */
public interface ProjectRepository extends JpaRepository<Project, Long> {

    /**
     * Returns the projects of a user.
     *
     * @param ownerId the id of the owner
     * @param sort    the order
     * @return the projects; empty if there are none
     */
    List<Project> findByOwnerId(Long ownerId, Sort sort);

    /**
     * Finds a project, only if it belongs to the given user.
     *
     * @param id      the id of the project
     * @param ownerId the id of the owner
     * @return the project, or an empty {@code Optional} if it does not exist or is someone else's
     */
    Optional<Project> findByIdAndOwnerId(Long id, Long ownerId);

    /**
     * Tells whether a project exists and belongs to the given user.
     *
     * @param id      the id of the project
     * @param ownerId the id of the owner
     * @return {@code true} only if both are true
     */
    boolean existsByIdAndOwnerId(Long id, Long ownerId);
}

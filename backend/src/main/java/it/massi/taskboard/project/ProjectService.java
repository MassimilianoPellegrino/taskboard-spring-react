package it.massi.taskboard.project;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.massi.taskboard.user.UserRepository;

/**
 * The business logic for projects: creating, reading and deleting them, always for one user.
 * <p>
 * Like {@code TaskService}, it returns {@link ProjectResponse}, never the entity.
 * The {@code ownerId} parameter always comes from the access token, never from the request.
 */
@Service
@Transactional(readOnly = true)
public class ProjectService {
    private final ProjectRepository repository;
    private final UserRepository userRepository;

    /**
     * Creates the service on top of the given repositories.
     *
     * @param repository     where the projects are stored
     * @param userRepository where the users are stored, to link a project to its owner
     */
    public ProjectService(ProjectRepository repository, UserRepository userRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
    }

    /**
     * Creates a new project for a user and saves it.
     * <p>
     * {@code getReferenceById} returns a proxy with only the id, without a SELECT on users:
     * to write {@code owner_id} the id is all Hibernate needs.
     *
     * @param name    the name of the project
     * @param ownerId the id of the user who creates it
     * @return the saved project, with its id assigned
     */
    @Transactional
    public ProjectResponse create(String name, Long ownerId) {
        Project project = new Project(name, userRepository.getReferenceById(ownerId));
        return ProjectResponse.from(repository.save(project));
    }

    /**
     * Returns the projects of a user, ordered by id.
     *
     * @param ownerId the id of the user
     * @return the projects; empty if there are none
     */
    public List<ProjectResponse> findAll(Long ownerId) {
        return repository.findByOwnerId(ownerId, Sort.by("id")).stream()
                .map(ProjectResponse::from)
                .toList();
    }

    /**
     * Returns a project of a user.
     *
     * @param id      the id of the project
     * @param ownerId the id of the user
     * @return the project
     * @throws ProjectNotFoundException if it does not exist or belongs to someone else
     */
    public ProjectResponse findById(Long id, Long ownerId) {
        return repository.findByIdAndOwnerId(id, ownerId)
                .map(ProjectResponse::from)
                .orElseThrow(() -> new ProjectNotFoundException(id));
    }

    /**
     * Deletes a project of a user, with all its tasks.
     * <p>
     * The tasks are deleted by the database ({@code ON DELETE CASCADE} on their foreign key).
     *
     * @param id      the id of the project
     * @param ownerId the id of the user
     * @throws ProjectNotFoundException if it does not exist or belongs to someone else
     */
    @Transactional
    public void deleteById(Long id, Long ownerId) {
        Project project = repository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ProjectNotFoundException(id));
        repository.delete(project);
    }
}

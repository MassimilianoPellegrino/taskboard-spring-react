package it.massi.taskboard.project;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import it.massi.taskboard.user.UserRepository;

/** The {@code ownerId} always comes from the access token, never from the request. */
@Service
@Transactional(readOnly = true)
public class ProjectService {
    private final ProjectRepository repository;
    private final UserRepository userRepository;

    public ProjectService(ProjectRepository repository, UserRepository userRepository) {
        this.repository = repository;
        this.userRepository = userRepository;
    }

    /** {@code getReferenceById} avoids a SELECT on users: the id is enough to write {@code owner_id}. */
    @Transactional
    public ProjectResponse create(String name, Long ownerId) {
        Project project = new Project(name, userRepository.getReferenceById(ownerId));
        return ProjectResponse.from(repository.save(project));
    }

    public List<ProjectResponse> findAll(Long ownerId) {
        return repository.findByOwnerId(ownerId, Sort.by("id")).stream()
                .map(ProjectResponse::from)
                .toList();
    }

    public ProjectResponse findById(Long id, Long ownerId) {
        return repository.findByIdAndOwnerId(id, ownerId)
                .map(ProjectResponse::from)
                .orElseThrow(() -> new ProjectNotFoundException(id));
    }

    /** The database deletes the tasks too ({@code ON DELETE CASCADE}). */
    @Transactional
    public void deleteById(Long id, Long ownerId) {
        Project project = repository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(() -> new ProjectNotFoundException(id));
        repository.delete(project);
    }
}

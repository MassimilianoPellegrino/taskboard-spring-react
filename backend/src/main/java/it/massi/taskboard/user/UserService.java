package it.massi.taskboard.user;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the users. Creating them (registration) is the job of {@code AuthService}.
 */
@Service
@Transactional(readOnly = true)
public class UserService {
    private final UserRepository repository;

    /**
     * Creates the service on top of the given repository.
     *
     * @param repository where the users are stored
     */
    public UserService(UserRepository repository) {
        this.repository = repository;
    }

    /**
     * Returns the user with the given id.
     *
     * @param id the id of the user
     * @return the user
     * @throws UserNotFoundException if no user has that id
     */
    public UserResponse findById(Long id) {
        return repository.findById(id)
                .map(UserResponse::from)
                .orElseThrow(() -> new UserNotFoundException(id));
    }

    /**
     * Returns all the users, ordered by id.
     *
     * @return the users
     */
    public List<UserResponse> findAll() {
        return repository.findAll(Sort.by("id")).stream()
                .map(UserResponse::from)
                .toList();
    }
}

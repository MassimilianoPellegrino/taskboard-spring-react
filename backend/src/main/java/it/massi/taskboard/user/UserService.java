package it.massi.taskboard.user;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Only reads: the registration is in {@code AuthService}. */
@Service
@Transactional(readOnly = true)
public class UserService {
    private final UserRepository repository;

    public UserService(UserRepository repository) {
        this.repository = repository;
    }

    public UserResponse findById(Long id) {
        return repository.findById(id)
                .map(UserResponse::from)
                .orElseThrow(() -> new UserNotFoundException(id));
    }

    public List<UserResponse> findAll() {
        return repository.findAll(Sort.by("id")).stream()
                .map(UserResponse::from)
                .toList();
    }
}

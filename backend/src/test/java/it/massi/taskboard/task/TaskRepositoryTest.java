package it.massi.taskboard.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import it.massi.taskboard.project.Project;
import it.massi.taskboard.project.ProjectRepository;
import it.massi.taskboard.user.AppUser;
import it.massi.taskboard.user.Role;
import it.massi.taskboard.user.UserRepository;

/**
 * Tests of {@link TaskRepository} on a real PostgreSQL, started in Docker by Testcontainers.
 * <p>
 * Flyway applies the real migrations, and {@code ddl-auto: validate} checks that the entities match them.
 * Every test runs in a transaction that is rolled back at the end: the tests do not see each other's data.
 */
@DataJpaTest
@Testcontainers
class TaskRepositoryTest {

    // static: one container for the whole class, not one per test
    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    @Autowired
    TaskRepository taskRepository;

    @Autowired
    ProjectRepository projectRepository;

    @Autowired
    UserRepository userRepository;

    AppUser alice;
    AppUser bob;
    Project move;

    @BeforeEach
    void createUsersAndAProject() {
        alice = userRepository.save(new AppUser("alice", "hash", Role.USER));
        bob = userRepository.save(new AppUser("bob", "hash", Role.USER));
        move = projectRepository.save(new Project("Move house", alice));
    }

    /**
     * Guards the derived query: if a {@code getProjectId()} is ever added to {@link Task},
     * Spring Data reads it as a property and this query breaks (see the Javadoc of the repository).
     */
    @Test
    void findByProjectIdAndProjectOwnerIdReturnsOnlyTheTasksOfThatProject() {
        Project java = projectRepository.save(new Project("Learn Java", alice));
        taskRepository.save(new Task("Pack boxes", move));
        taskRepository.save(new Task("Call movers", move));
        taskRepository.save(new Task("Study streams", java));

        Page<Task> page = taskRepository.findByProjectIdAndProjectOwnerId(move.getId(), alice.getId(), PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent())
                .extracting(Task::getTitle)
                .containsExactlyInAnyOrder("Pack boxes", "Call movers");
    }

    /**
     * The safety belt of the query: asked with the id of another user, a project with tasks
     * gives an empty page, even when the caller forgets to check the owner first.
     */
    @Test
    void findByProjectIdAndProjectOwnerIdFindsNothingForAnotherUser() {
        taskRepository.save(new Task("Pack boxes", move));

        Page<Task> page = taskRepository.findByProjectIdAndProjectOwnerId(move.getId(), bob.getId(), PageRequest.of(0, 10));

        assertThat(page.getContent()).isEmpty();
        assertThat(page.getTotalElements()).isZero();
    }

    /**
     * The heart of "every user sees only their own tasks": the path task → project → owner.
     */
    @Test
    void findByProjectOwnerIdReturnsOnlyTheTasksOfThatUser() {
        Project bobsProject = projectRepository.save(new Project("Bob's garden", bob));
        taskRepository.save(new Task("Pack boxes", move));
        taskRepository.save(new Task("Plant roses", bobsProject));

        Page<Task> alicesTasks = taskRepository.findByProjectOwnerId(alice.getId(), PageRequest.of(0, 10));

        assertThat(alicesTasks.getContent())
                .extracting(Task::getTitle)
                .containsExactly("Pack boxes");
    }

    @Test
    void findByIdAndProjectOwnerIdFindsNothingForAnotherUser() {
        Task task = taskRepository.save(new Task("Pack boxes", move));

        assertThat(taskRepository.findByIdAndProjectOwnerId(task.getId(), alice.getId())).isPresent();
        assertThat(taskRepository.findByIdAndProjectOwnerId(task.getId(), bob.getId())).isEmpty();
    }

    @Test
    void findByProjectOwnerIdAndCompletedReturnsOnlyTasksInThatState() {
        Task done = new Task("Buy milk", move);
        done.complete();
        taskRepository.save(done);
        taskRepository.save(new Task("Study Java", move));

        Page<Task> page = taskRepository.findByProjectOwnerIdAndCompleted(alice.getId(), true, PageRequest.of(0, 10));

        assertThat(page.getContent())
                .extracting(Task::getTitle)
                .containsExactly("Buy milk");
    }

    @Test
    void pagesAreCutAndCountedByTheDatabase() {
        for (int i = 1; i <= 5; i++) {
            taskRepository.save(new Task("Task " + i, move));
        }

        Page<Task> second = taskRepository.findByProjectOwnerId(alice.getId(), PageRequest.of(1, 2, Sort.by("id")));

        assertThat(second.getContent())
                .extracting(Task::getTitle)
                .containsExactly("Task 3", "Task 4");
        assertThat(second.getTotalElements()).isEqualTo(5);
        assertThat(second.getTotalPages()).isEqualTo(3);
    }

    @Test
    void titleLongerThanTheColumnIsRejectedByTheDatabase() {
        String title = "x".repeat(201);

        // saveAndFlush: send the SQL now, so the error is thrown inside the lambda
        assertThatThrownBy(() -> taskRepository.saveAndFlush(new Task(title, move)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}

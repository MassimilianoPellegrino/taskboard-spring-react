package it.massi.taskboard;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import it.massi.taskboard.project.ProjectService;
import it.massi.taskboard.task.Task;
import it.massi.taskboard.task.TaskRepository;
import it.massi.taskboard.task.TaskResponse;
import it.massi.taskboard.task.TaskService;

class TaskboardIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    ProjectService projectService;

    @Autowired
    TaskService taskService;

    @Autowired
    TaskRepository taskRepository;

    /**
     * Guards the {@code @Transactional} on {@link TaskService#complete}: without it the method inherits
     * {@code readOnly = true}, Hibernate never writes the change, and the API answers
     * {@code completed: true} while the database still says false.
     * The unit test with mocks cannot see this: here the task is read again from the database.
     */
    @Test
    void completeIsReallySavedInTheDatabase() {
        Long alice = register("alice");
        Long projectId = projectService.create("Learn Java", alice).id();
        TaskResponse created = taskService.create("Study Java", projectId, alice);

        taskService.complete(created.id(), alice);

        Task fromDatabase = taskRepository.findById(created.id()).orElseThrow();
        assertThat(fromDatabase.isCompleted()).isTrue();
    }

    /** The same guard, for {@link TaskService#reopen}. */
    @Test
    void reopenIsReallySavedInTheDatabase() {
        Long alice = register("alice");
        Long projectId = projectService.create("Learn Java", alice).id();
        TaskResponse created = taskService.create("Study Java", projectId, alice);
        taskService.complete(created.id(), alice);

        taskService.reopen(created.id(), alice);

        Task fromDatabase = taskRepository.findById(created.id()).orElseThrow();
        assertThat(fromDatabase.isCompleted()).isFalse();
    }

    @Test
    void createAProjectAddATaskAndListTheTasksOfTheProject() {
        String token = accessTokenOfNewUser("alice");

        String projectUrl = mvc.post().uri("/api/projects")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Move house"}
                        """)
                .exchange()
                .getResponse()
                .getHeader("Location");
        Long projectId = Long.valueOf(projectUrl.substring(projectUrl.lastIndexOf('/') + 1));

        createTask(token, "Pack boxes", projectId);

        assertThat(mvc.get().uri(projectUrl + "/tasks").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"content": [{"title": "Pack boxes", "completed": false,
                                      "project": {"id": %d, "name": "Move house"}}],
                         "page": {"totalElements": 1}}
                        """.formatted(projectId));
    }

    @Test
    void deletingAProjectDeletesItsTasksAndNothingElse() {
        String token = accessTokenOfNewUser("alice");
        Long deleted = createProject(token, "Move house");
        createTask(token, "Pack boxes", deleted);
        createTask(token, "Call the movers", deleted);
        Long kept = createProject(token, "Garden");
        Long keptTask = createTask(token, "Plant tomatoes", kept);

        assertThat(mvc.delete().uri("/api/projects/" + deleted).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .hasStatus(HttpStatus.NO_CONTENT);

        assertThat(mvc.get().uri("/api/projects/" + deleted).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/projects/" + kept).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .hasStatusOk();
        assertThat(taskRepository.findAll()).extracting(Task::getId).containsExactly(keptTask);
    }

    @Test
    void createATaskInAProjectThatDoesNotExistReturns422AndSavesNothing() {
        String token = accessTokenOfNewUser("alice");

        assertThat(mvc.post().uri("/api/tasks")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "Pack boxes", "projectId": 99999}
                        """))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);

        assertThat(taskRepository.count()).isZero();
    }
}

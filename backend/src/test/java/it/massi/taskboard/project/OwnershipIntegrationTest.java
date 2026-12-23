package it.massi.taskboard.project;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import it.massi.taskboard.AbstractIntegrationTest;
import it.massi.taskboard.task.Task;
import it.massi.taskboard.task.TaskRepository;

/**
 * "Every user sees only their own projects": alice creates a project and a task,
 * bob tries everything on them. For bob, alice's data must look exactly like data that does not exist.
 */
class OwnershipIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    TaskRepository taskRepository;

    String bob;
    Long alicesProject;
    Long alicesTask;

    @BeforeEach
    void aliceCreatesAProjectWithATask() {
        String alice = accessTokenOfNewUser("alice");
        alicesProject = createProject(alice, "Move house");
        alicesTask = createTask(alice, "Pack boxes", alicesProject);
        bob = accessTokenOfNewUser("bob");
    }

    @Test
    void bobsListsAreEmpty() {
        assertThat(mvc.get().uri("/api/projects").header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("[]");

        assertThat(mvc.get().uri("/api/tasks").header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"content": [], "page": {"totalElements": 0}}
                        """);
    }

    /**
     * 404, not 403: a 403 would tell bob that project exists.
     */
    @Test
    void bobGets404ForAlicesProjectAsForAProjectThatDoesNotExist() {
        assertThat(mvc.get().uri("/api/projects/" + alicesProject).header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/projects/" + alicesProject + "/tasks").header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/projects/99999").header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void bobCannotReadCompleteOrDeleteAlicesTask() {
        assertThat(mvc.get().uri("/api/tasks/" + alicesTask).header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.post().uri("/api/tasks/" + alicesTask + "/complete").header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.delete().uri("/api/tasks/" + alicesTask).header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .hasStatus(HttpStatus.NOT_FOUND);

        // and nothing changed in the database
        assertThat(taskRepository.findById(alicesTask)).hasValueSatisfying(task -> assertThat(task.isCompleted()).isFalse());
    }

    @Test
    void bobCannotReopenAlicesTask() {
        Task task = taskRepository.findById(alicesTask).orElseThrow();
        task.complete();
        taskRepository.save(task);

        assertThat(mvc.post().uri("/api/tasks/" + alicesTask + "/reopen").header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .hasStatus(HttpStatus.NOT_FOUND);

        assertThat(taskRepository.findById(alicesTask)).hasValueSatisfying(t -> assertThat(t.isCompleted()).isTrue());
    }

    @Test
    void bobCannotDeleteAlicesProject() {
        assertThat(mvc.delete().uri("/api/projects/" + alicesProject).header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .hasStatus(HttpStatus.NOT_FOUND);

        // the task is still there, so its project is too
        assertThat(taskRepository.existsById(alicesTask)).isTrue();
    }

    @Test
    void bobCannotAddATaskToAlicesProject() {
        assertThat(mvc.post().uri("/api/tasks")
                .header(HttpHeaders.AUTHORIZATION, bearer(bob))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "Sneaky", "projectId": %d}
                        """.formatted(alicesProject)))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .bodyJson()
                .extractingPath("$.detail").isEqualTo("Project " + alicesProject + " does not exist");

        assertThat(taskRepository.count()).isEqualTo(1);
    }
}

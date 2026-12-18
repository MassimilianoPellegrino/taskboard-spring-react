package it.massi.taskboard.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import it.massi.taskboard.project.Project;
import it.massi.taskboard.user.AppUser;
import it.massi.taskboard.user.Role;

/**
 * Unit tests of the {@link Task} entity: plain Java, no Spring, no database.
 */
class TaskTest {

    // every task needs a project, every project an owner: plain objects, never saved
    private final Project project = new Project("Move house", new AppUser("alice", "hash", Role.USER));

    @Test
    void newTaskIsNotCompleted() {
        Task task = new Task("Buy milk", project);

        assertThat(task.isCompleted()).isFalse();
    }

    @Test
    void titleIsStripped() {
        Task task = new Task("  Buy milk  ", project);

        assertThat(task.getTitle()).isEqualTo("Buy milk");
    }

    // One test method, run once for each value: null, "", "   " and a tab.
    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "\t"})
    void blankTitleIsRejected(String title) {
        assertThatThrownBy(() -> new Task(title, project))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Task title must not be blank");
    }

    @Test
    void taskWithoutProjectIsRejected() {
        assertThatThrownBy(() -> new Task("Buy milk", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Task must belong to a project");
    }

    @Test
    void completeMarksTheTaskAsCompleted() {
        Task task = new Task("Study Java", project);

        task.complete();

        assertThat(task.isCompleted()).isTrue();
    }
}

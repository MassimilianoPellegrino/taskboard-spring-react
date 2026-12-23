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

class TaskTest {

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

    @Test
    void reopenMarksTheTaskAsNotCompleted() {
        Task task = new Task("Study Java", project);
        task.complete();

        task.reopen();

        assertThat(task.isCompleted()).isFalse();
    }
}

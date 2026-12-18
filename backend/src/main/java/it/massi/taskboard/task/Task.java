package it.massi.taskboard.task;

import it.massi.taskboard.project.Project;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * A single activity on the board, for example "Buy milk".
 * <p>
 * It is a JPA entity stored in the {@code tasks} table. A task is created without an id:
 * the database assigns it the first time the task is saved. A task always has a
 * non-blank title, it always belongs to a {@link Project}, and once completed it stays completed.
 * <p>
 * It has no owner of its own: the owner of a task is the owner of its project.
 */
@Entity
@Table(name = "tasks")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Not final: Hibernate must be able to fill it after calling the empty constructor.
    // No setter, so from the outside it still cannot change.
    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false)
    private boolean completed;

    // LAZY: loading a task does not load its project, Hibernate puts a proxy here.
    // getProject() is safe again: Jackson never sees Task, only TaskResponse.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id")
    private Project project;

    /**
     * Used only by Hibernate, which creates an empty object and then fills its fields.
     */
    protected Task() {
    }

    /**
     * Creates a new task that is not completed and has no id yet.
     * Spaces at the start and at the end of the title are removed.
     *
     * @param title   the text that describes the task
     * @param project the project it belongs to
     * @throws IllegalArgumentException if the title is {@code null}, empty or only spaces,
     *                                  or if the project is {@code null}
     */
    public Task(String title, Project project) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Task title must not be blank");
        }
        if (project == null) {
            throw new IllegalArgumentException("Task must belong to a project");
        }
        this.title = title.strip();
        this.project = project;
    }

    /**
     * Returns the id assigned by the database.
     *
     * @return the id, or {@code null} if the task has never been saved
     */
    public Long getId() {
        return id;
    }

    /**
     * Returns the title of the task.
     *
     * @return the title given when the task was created
     */
    public String getTitle() {
        return title;
    }

    /**
     * Tells whether the task has been completed.
     *
     * @return {@code true} if {@link #complete()} has been called, {@code false} otherwise
     */
    public boolean isCompleted() {
        return completed;
    }

    /**
     * Returns the project the task belongs to.
     * <p>
     * The relation is LAZY: unless the query loaded it (for example with an entity graph),
     * this is a Hibernate proxy. Its {@code getId()} needs no query; any other method
     * loads the project, and fails with a {@code LazyInitializationException}
     * if the transaction is already closed.
     *
     * @return the project, never {@code null}
     */
    public Project getProject() {
        return project;
    }

    /**
     * Marks the task as completed. There is no way to undo it.
     */
    public void complete() {
        this.completed = true;
    }

    @Override
    public String toString() {
        return "Task{id=" + id + ", title='" + title + "', completed=" + completed
                // only the id: it needs no query, so toString() is safe even outside a transaction
                + ", projectId=" + project.getId() + "}";
    }
}

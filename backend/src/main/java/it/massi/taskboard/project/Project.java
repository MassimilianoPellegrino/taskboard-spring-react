package it.massi.taskboard.project;

import it.massi.taskboard.user.AppUser;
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
 * A group of tasks, for example "Moving house".
 * <p>
 * It is a JPA entity stored in the {@code projects} table. The relation is one-way:
 * a task knows its project, but a project does not keep the list of its tasks.
 * To get them, ask the task repository.
 * <p>
 * Every project belongs to a user, its owner: only the owner can see it and its tasks.
 */
@Entity
@Table(name = "projects")
public class Project {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    // Many projects, one owner: the foreign key owner_id is here, on the "many" side.
    // LAZY: listing projects does not load their owners.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id")
    private AppUser owner;

    /**
     * Used only by Hibernate, which creates an empty object and then fills its fields.
     */
    protected Project() {
    }

    /**
     * Creates a new project with no id yet: the database assigns it when the project is saved.
     *
     * @param name  the name of the project
     * @param owner the user it belongs to
     * @throws IllegalArgumentException if the name is {@code null}, empty or only spaces,
     *                                  or if the owner is {@code null}
     */
    public Project(String name, AppUser owner) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Project name must not be blank");
        }
        if (owner == null) {
            throw new IllegalArgumentException("Project owner must not be null");
        }
        this.name = name.strip();
        this.owner = owner;
    }

    /**
     * Returns the id assigned by the database.
     *
     * @return the id, or {@code null} if the project has never been saved
     */
    public Long getId() {
        return id;
    }

    /**
     * Returns the name of the project.
     *
     * @return the name given when the project was created
     */
    public String getName() {
        return name;
    }

    /**
     * Returns the owner. LAZY: a Hibernate proxy, whose {@code getId()} needs no query.
     *
     * @return the user the project belongs to
     */
    public AppUser getOwner() {
        return owner;
    }

    @Override
    public String toString() {
        return "Project{id=" + id + ", name='" + name + "'}";
    }
}

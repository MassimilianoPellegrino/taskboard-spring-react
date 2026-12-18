package it.massi.taskboard.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Someone who can log in, stored in the {@code users} table.
 * <p>
 * Called {@code AppUser} and not {@code User}: Spring Security already has a class
 * {@code User}, used in {@code DatabaseUserDetailsService}.
 * It keeps the BCrypt hash of the password, never the password itself.
 */
@Entity
@Table(name = "users")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50, unique = true)
    private String username;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    // STRING saves "ADMIN"; ORDINAL would save the position (1), which changes
    // as soon as someone reorders the enum or adds a value in the middle.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    /**
     * Used only by Hibernate, which creates an empty object and then fills its fields.
     */
    protected AppUser() {
    }

    /**
     * Creates a new user with no id yet.
     *
     * @param username     the name used to log in
     * @param passwordHash the BCrypt hash of the password (from {@code PasswordEncoder.encode})
     * @param role         the role
     * @throws IllegalArgumentException if a value is missing
     */
    public AppUser(String username, String passwordHash, Role role) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username must not be blank");
        }
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("Password hash must not be blank");
        }
        if (role == null) {
            throw new IllegalArgumentException("Role must not be null");
        }
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    /**
     * Returns the id assigned by the database.
     *
     * @return the id, or {@code null} if the user has never been saved
     */
    public Long getId() {
        return id;
    }

    /**
     * Returns the name used to log in.
     *
     * @return the username
     */
    public String getUsername() {
        return username;
    }

    /**
     * Returns the BCrypt hash of the password.
     *
     * @return the hash, never the password
     */
    public String getPasswordHash() {
        return passwordHash;
    }

    /**
     * Returns the role.
     *
     * @return the role
     */
    public Role getRole() {
        return role;
    }

    /**
     * Gives the user another role. It applies from the next access token:
     * the tokens already issued keep the old role until they expire.
     *
     * @param role the new role
     */
    public void changeRole(Role role) {
        if (role == null) {
            throw new IllegalArgumentException("Role must not be null");
        }
        this.role = role;
    }

    @Override
    public String toString() {
        // no password hash: toString() ends up in logs
        return "AppUser{id=" + id + ", username='" + username + "', role=" + role + "}";
    }
}

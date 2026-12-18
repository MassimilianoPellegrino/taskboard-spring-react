package it.massi.taskboard.user;

/**
 * What kind of user someone is. Stored as text in {@code users.role}.
 * <p>
 * In the access token it becomes the claim {@code "roles": ["ADMIN"]}, and Spring turns it
 * into the authority {@code ROLE_ADMIN}, the one that {@code hasRole("ADMIN")} looks for.
 */
public enum Role {
    /** Every registered user: sees and changes only their own projects and tasks. */
    USER,
    /** Can also use the endpoints under {@code /api/admin}. */
    ADMIN
}

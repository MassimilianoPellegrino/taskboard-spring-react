package it.massi.taskboard.user;

/**
 * How a user is shown to the clients of the API: never with the password hash.
 *
 * @param id       the id of the user
 * @param username the username
 * @param role     the role
 */
public record UserResponse(Long id, String username, Role role) {

    /**
     * Converts an entity into its API form.
     *
     * @param user the entity to convert
     * @return the response with the same data
     */
    public static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getRole());
    }
}

package it.massi.taskboard.auth;

import jakarta.validation.constraints.NotBlank;

/**
 * The JSON body of {@code POST /api/auth/login}.
 *
 * @param username the username
 * @param password the password
 */
public record LoginRequest(
        @NotBlank(message = "Username is required") String username,
        @NotBlank(message = "Password is required") String password) {
}

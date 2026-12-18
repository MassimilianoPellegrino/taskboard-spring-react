package it.massi.taskboard.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The JSON body of {@code POST /api/auth/register}.
 * <p>
 * No role here: whoever registers is a {@code USER}. A role field would let anyone
 * make themselves {@code ADMIN} (mass assignment).
 *
 * @param username the name used to log in
 * @param password the password, in clear: it travels only over HTTPS and is saved only as a hash
 */
public record RegisterRequest(
        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
        @Pattern(regexp = "[a-zA-Z0-9._-]*",
                message = "Username can contain only letters, digits, dot, underscore and hyphen")
        String username,

        @NotBlank(message = "Password is required")
        @Size(min = 8, message = "Password must be at least 8 characters")
        @MaxUtf8Bytes(value = 72, message = "Password is too long (at most 72 bytes)")
        String password) {
}

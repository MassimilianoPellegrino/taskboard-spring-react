package it.massi.taskboard.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** There is no role here on purpose: it would let anyone register as {@code ADMIN} (mass assignment). */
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

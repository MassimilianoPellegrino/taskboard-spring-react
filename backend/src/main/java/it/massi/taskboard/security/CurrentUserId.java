package it.massi.taskboard.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.security.core.annotation.AuthenticationPrincipal;

/**
 * Put on a controller parameter, it receives the id of the user who sent the request,
 * read from the {@code sub} of the access token, already checked:
 * <pre>{@code
 * public ProjectResponse findById(@PathVariable Long id, @CurrentUserId Long userId)
 * }</pre>
 * It is {@link AuthenticationPrincipal} with an expression: the principal is the {@code Jwt},
 * {@code subject} is its {@code getSubject()}, and {@code Long.valueOf} turns it into a number.
 * Without this annotation, every method would repeat {@code Long.valueOf(jwt.getSubject())}.
 * <p>
 * The owner always comes from here, never from the body or the URL: those the client can write.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@AuthenticationPrincipal(expression = "T(java.lang.Long).valueOf(subject)")
public @interface CurrentUserId {
}

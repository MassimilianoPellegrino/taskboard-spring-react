package it.massi.taskboard.error;

import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import it.massi.taskboard.auth.InvalidRefreshTokenException;
import it.massi.taskboard.auth.UsernameTakenException;

/**
 * The "complaints office" of the API: turns every exception that leaves a controller
 * into an HTTP response in the standard {@link ProblemDetail} format (RFC 9457).
 * <p>
 * It extends {@link ResponseEntityExceptionHandler}, which already handles the exceptions
 * thrown by Spring MVC itself (malformed JSON, {@code /api/tasks/abc}, unknown URL...)
 * with the right status. Without it, the catch-all handler below would turn all of them into 500.
 * <p>
 * Which handler runs: the one for the most specific class of the exception.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Any {@link NotFoundException}: the resource in the URL does not exist.
     *
     * @param e the exception, for example a {@code TaskNotFoundException}
     * @return 404 with the message of the exception as {@code detail}
     */
    @ExceptionHandler(NotFoundException.class)
    public ProblemDetail handleNotFound(NotFoundException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /**
     * The body of the request points to something that does not exist.
     *
     * @param e the exception
     * @return 422 Unprocessable Content: the JSON is well formed, but its content makes no sense
     */
    @ExceptionHandler(InvalidReferenceException.class)
    public ProblemDetail handleInvalidReference(InvalidReferenceException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT, e.getMessage());
    }

    /**
     * The client asked to sort by a field that is not allowed.
     *
     * @param e the exception
     * @return 400 with the field in the {@code detail}
     */
    @ExceptionHandler(InvalidSortException.class)
    public ProblemDetail handleInvalidSort(InvalidSortException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
    }

    /**
     * The username chosen at registration is already used.
     *
     * @param e the exception
     * @return 409 Conflict: the request is valid, but it conflicts with what is already there
     */
    @ExceptionHandler(UsernameTakenException.class)
    public ProblemDetail handleUsernameTaken(UsernameTakenException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, e.getMessage());
    }

    /**
     * Wrong credentials at login. The {@code AuthenticationManager} is called by the login
     * controller, so its exception reaches this class: without this handler the catch-all
     * below would answer 500.
     * <p>
     * The 401 of a missing or invalid access token is not handled here: it is answered by the
     * security filters, before the request reaches any controller.
     *
     * @param e the exception (wrong password and unknown user alike)
     * @return 401 with the same message in both cases, so nobody can find out which usernames exist
     */
    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthentication(AuthenticationException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Invalid username or password");
    }

    /**
     * The refresh token is unknown, expired, revoked or already used.
     *
     * @param e the exception
     * @return 401
     */
    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ProblemDetail handleInvalidRefreshToken(InvalidRefreshTokenException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, e.getMessage());
    }

    /**
     * A {@code @PreAuthorize} refused the call. That check runs in the proxy around the method,
     * after the filters: its exception reaches this class, and the catch-all would answer 500.
     * (The {@code hasRole} rules of {@code SecurityConfig} answer 403 by themselves, in the filters.)
     *
     * @param e the exception
     * @return 403
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "You are not allowed to do this");
    }

    /**
     * {@code @Valid} failed. The parent class already answers 400 with a {@link ProblemDetail};
     * here it is completed with an {@code errors} map, field → message, so that the frontend
     * can show each message under the right field.
     * <p>
     * It is an {@code @Override}, not a new {@code @ExceptionHandler}: two handlers for the
     * same exception would stop the application at startup.
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            // a field can break two rules at once: keep one message per field
            errors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        ProblemDetail problem = ex.getBody();
        problem.setDetail("Some fields are not valid");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    /**
     * Everything else: a bug, the database down, a validation gap...
     * <p>
     * The client gets a generic message: the real one can contain SQL, table and column names.
     * The details go only to the server log, with the whole stack trace.
     *
     * @param e the unexpected exception
     * @return 500 with a generic {@code detail}
     */
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception e) {
        log.error("Unexpected error", e);
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred");
    }
}

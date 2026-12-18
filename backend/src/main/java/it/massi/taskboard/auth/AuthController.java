package it.massi.taskboard.auth;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import it.massi.taskboard.security.CurrentUserId;
import it.massi.taskboard.user.UserResponse;
import it.massi.taskboard.user.UserService;
import jakarta.validation.Valid;

/**
 * Registration, login, refresh, logout, the CSRF token and "who am I", under {@code /api/auth}.
 * <p>
 * The access token travels in the JSON body; the refresh token in an HttpOnly cookie
 * ({@link RefreshTokenCookie}). Refresh and logout read the cookie, and need the CSRF token
 * in the {@code X-XSRF-TOKEN} header (see {@code SecurityConfig}).
 * <p>
 * All open to everyone ({@code permitAll} in {@code SecurityConfig}), except {@code /me}.
 * {@code @SecurityRequirements} with no value says the same to the API documentation.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final UserService userService;
    private final RefreshTokenCookie refreshTokenCookie;

    /**
     * Receives its dependencies from Spring.
     *
     * @param authService        the authentication service
     * @param userService        the user service, for {@code /me}
     * @param refreshTokenCookie builds the refresh token cookie
     */
    public AuthController(AuthService authService, UserService userService, RefreshTokenCookie refreshTokenCookie) {
        this.authService = authService;
        this.userService = userService;
        this.refreshTokenCookie = refreshTokenCookie;
    }

    /**
     * {@code POST /api/auth/register} with {@code {"username": "alice", "password": "..."}}.
     *
     * @param request the JSON body, checked by {@code @Valid}
     * @return 201 with the new user (400 if the body is not valid, 409 if the username is taken)
     */
    @SecurityRequirements
    @ApiResponse(responseCode = "201", description = "User created")
    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        UserResponse created = authService.register(request.username(), request.password());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /**
     * {@code POST /api/auth/login} with {@code {"username": "alice", "password": "..."}}.
     *
     * @param request the JSON body
     * @return 200 with the access token, and the refresh token in a cookie (401 if the credentials are wrong)
     */
    @SecurityRequirements
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return withRefreshCookie(authService.login(request.username(), request.password()));
    }

    /**
     * {@code POST /api/auth/refresh}: a new access token, and a new refresh token in the cookie.
     * No body: the refresh token is the cookie. Needs the CSRF header.
     *
     * @param refreshToken the value of the refresh token cookie, if the browser sent it
     * @return 200 with the new access token (401 if the cookie is missing or the token cannot be used,
     *         403 if the CSRF header is missing or wrong)
     */
    @SecurityRequirements
    @Operation(summary = "New access token from the refresh token cookie",
            description = "The browser sends the cookie by itself. In Swagger UI call GET /api/auth/csrf once first: "
                    + "it sets the XSRF-TOKEN cookie, which Swagger UI copies into the X-XSRF-TOKEN header.")
    @PostMapping("/refresh")
    public ResponseEntity<TokenResponse> refresh(
            @Parameter(hidden = true) @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
        if (refreshToken == null || refreshToken.isEmpty()) {
            throw new InvalidRefreshTokenException();
        }
        return withRefreshCookie(authService.refresh(refreshToken));
    }

    /**
     * {@code POST /api/auth/logout}: revokes the refresh token of the cookie and deletes the cookie.
     * Open even without an access token: an expired one must not prevent the logout. Needs the CSRF header.
     *
     * @param refreshToken the value of the refresh token cookie, if the browser sent it
     * @return 204, also if there was no cookie
     */
    @SecurityRequirements
    @ApiResponse(responseCode = "204", description = "Logged out")
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Parameter(hidden = true) @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
        if (refreshToken != null && !refreshToken.isEmpty()) {
            authService.logout(refreshToken);
        }
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.clear())
                .build();
    }

    /**
     * {@code GET /api/auth/csrf}: makes sure the browser has the {@code XSRF-TOKEN} cookie.
     * The frontend calls it before refresh and logout when the cookie is missing,
     * then copies the cookie into the {@code X-XSRF-TOKEN} header.
     * <p>
     * Asking for the token ({@code getToken()}) is what makes Spring Security write the cookie.
     *
     * @param csrfToken the CSRF token of this request, given by Spring Security
     * @return 204; the token is in the {@code XSRF-TOKEN} cookie
     */
    @SecurityRequirements
    @Operation(summary = "Sets the XSRF-TOKEN cookie needed by refresh and logout")
    @ApiResponse(responseCode = "204", description = "Cookie set")
    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf(@Parameter(hidden = true) CsrfToken csrfToken) {
        csrfToken.getToken();
        return ResponseEntity.noContent().build();
    }

    /**
     * {@code GET /api/auth/me}: the user of the access token.
     *
     * @param userId the id in the token
     * @return 200 with the user
     */
    @GetMapping("/me")
    public UserResponse me(@CurrentUserId Long userId) {
        return userService.findById(userId);
    }

    private ResponseEntity<TokenResponse> withRefreshCookie(AuthTokens tokens) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.create(tokens.refreshToken()))
                .body(tokens.body());
    }
}

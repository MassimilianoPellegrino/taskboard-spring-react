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
 * The access token travels in the JSON body, the refresh token in an HttpOnly cookie
 * ({@link RefreshTokenCookie}). Refresh and logout are authenticated by that cookie, so they also need the
 * CSRF token (see {@code SecurityConfig}).
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService authService;
    private final UserService userService;
    private final RefreshTokenCookie refreshTokenCookie;

    public AuthController(AuthService authService, UserService userService, RefreshTokenCookie refreshTokenCookie) {
        this.authService = authService;
        this.userService = userService;
        this.refreshTokenCookie = refreshTokenCookie;
    }

    @SecurityRequirements
    @ApiResponse(responseCode = "201", description = "User created")
    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        UserResponse created = authService.register(request.username(), request.password());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @SecurityRequirements
    @PostMapping("/login")
    public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return withRefreshCookie(authService.login(request.username(), request.password()));
    }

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

    /** Open even without an access token: an expired one must not prevent the logout. */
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
     * Reading the token ({@code getToken()}) is what makes Spring Security write the {@code XSRF-TOKEN}
     * cookie.
     */
    @SecurityRequirements
    @Operation(summary = "Sets the XSRF-TOKEN cookie needed by refresh and logout")
    @ApiResponse(responseCode = "204", description = "Cookie set")
    @GetMapping("/csrf")
    public ResponseEntity<Void> csrf(@Parameter(hidden = true) CsrfToken csrfToken) {
        csrfToken.getToken();
        return ResponseEntity.noContent().build();
    }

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

package it.massi.taskboard.auth;

import java.time.Duration;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import it.massi.taskboard.security.JwtProperties;

/**
 * {@code SameSite=Strict} and {@code Path=/api/auth} keep the refresh token out of the requests started by
 * other sites and of the other API calls. The browser sends it by itself, so refresh and logout also need a
 * CSRF token (see {@code SecurityConfig}).
 */
@Component
public class RefreshTokenCookie {

    public static final String NAME = "refresh_token";

    private static final String PATH = "/api/auth";

    private final Duration maxAge;
    private final boolean secure;

    public RefreshTokenCookie(JwtProperties jwtProperties, RefreshCookieProperties cookieProperties) {
        this.maxAge = jwtProperties.refreshTokenExpiration();
        this.secure = cookieProperties.secure();
    }

    public String create(String refreshToken) {
        return build(refreshToken, maxAge).toString();
    }

    /** Same name and path, empty and already expired: the browser deletes the cookie. */
    public String clear() {
        return build("", Duration.ZERO).toString();
    }

    private ResponseCookie build(String value, Duration age) {
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path(PATH)
                .maxAge(age)
                .build();
    }
}

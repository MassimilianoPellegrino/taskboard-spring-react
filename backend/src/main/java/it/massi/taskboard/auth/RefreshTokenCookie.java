package it.massi.taskboard.auth;

import java.time.Duration;

import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import it.massi.taskboard.security.JwtProperties;

/**
 * Builds the cookie that carries the refresh token.
 * <ul>
 *   <li>{@code HttpOnly}: JavaScript cannot read it, so an XSS cannot steal it.</li>
 *   <li>{@code Secure}: sent only over HTTPS (and to {@code http://localhost}).</li>
 *   <li>{@code SameSite=Strict}: never sent with a request started by another site.</li>
 *   <li>{@code Path=/api/auth}: sent only to the auth endpoints, not with every API call.</li>
 * </ul>
 * The browser sends it by itself: that is why refresh and logout also need a CSRF token
 * (see {@code SecurityConfig}).
 */
@Component
public class RefreshTokenCookie {

    /** The name of the cookie. */
    public static final String NAME = "refresh_token";

    private static final String PATH = "/api/auth";

    private final Duration maxAge;
    private final boolean secure;

    /**
     * Receives the settings from Spring.
     *
     * @param jwtProperties    the JWT settings: the cookie lives as long as the refresh token
     * @param cookieProperties the cookie settings
     */
    public RefreshTokenCookie(JwtProperties jwtProperties, RefreshCookieProperties cookieProperties) {
        this.maxAge = jwtProperties.refreshTokenExpiration();
        this.secure = cookieProperties.secure();
    }

    /**
     * The cookie with a new refresh token.
     *
     * @param refreshToken the token
     * @return the value of the {@code Set-Cookie} header
     */
    public String create(String refreshToken) {
        return build(refreshToken, maxAge).toString();
    }

    /**
     * A cookie that deletes the current one: same name and path, empty, already expired.
     *
     * @return the value of the {@code Set-Cookie} header
     */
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

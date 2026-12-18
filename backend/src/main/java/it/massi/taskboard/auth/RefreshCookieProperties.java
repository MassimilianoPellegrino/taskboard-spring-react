package it.massi.taskboard.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The settings under {@code taskboard.refresh-cookie} in {@code application.yml}.
 *
 * @param secure whether the cookie is sent only over HTTPS; browsers treat {@code http://localhost}
 *               as secure, so it stays {@code true} also in development
 */
@ConfigurationProperties(prefix = "taskboard.refresh-cookie")
public record RefreshCookieProperties(boolean secure) {
}

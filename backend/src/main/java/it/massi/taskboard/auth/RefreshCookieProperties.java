package it.massi.taskboard.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Browsers treat {@code http://localhost} as secure, so {@code secure} stays {@code true} also in
 * development.
 */
@ConfigurationProperties(prefix = "taskboard.refresh-cookie")
public record RefreshCookieProperties(boolean secure) {
}

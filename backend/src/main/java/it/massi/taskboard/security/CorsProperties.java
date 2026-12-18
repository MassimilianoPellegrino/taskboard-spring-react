package it.massi.taskboard.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The settings under {@code taskboard.cors} in {@code application.yml}.
 *
 * @param allowedOrigins the origins whose JavaScript may call the API and read the responses;
 *                       several can be given separated by commas
 */
@ConfigurationProperties(prefix = "taskboard.cors")
public record CorsProperties(List<String> allowedOrigins) {
}

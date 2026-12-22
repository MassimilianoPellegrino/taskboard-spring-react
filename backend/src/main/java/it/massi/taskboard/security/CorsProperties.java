package it.massi.taskboard.security;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "taskboard.cors")
public record CorsProperties(List<String> allowedOrigins) {
}

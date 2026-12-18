package it.massi.taskboard.security;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The settings under {@code taskboard.jwt} in {@code application.yml}.
 * <p>
 * Spring fills the fields of the record from the keys with the same name
 * ({@code access-token-expiration} → {@code accessTokenExpiration}) and turns {@code 15m}
 * into a {@link Duration}. Unlike {@code @Value}, it keeps a group of related settings
 * in one typed object.
 *
 * @param secret                 Base64 of the HS256 key, at least 32 bytes
 * @param accessTokenExpiration  how long an access token is valid
 * @param refreshTokenExpiration how long a refresh token is valid
 */
@ConfigurationProperties(prefix = "taskboard.jwt")
public record JwtProperties(String secret, Duration accessTokenExpiration, Duration refreshTokenExpiration) {
}

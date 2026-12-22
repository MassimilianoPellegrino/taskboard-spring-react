package it.massi.taskboard.auth;

/** The refresh token is not here: it travels in an HttpOnly cookie ({@link RefreshTokenCookie}). */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}

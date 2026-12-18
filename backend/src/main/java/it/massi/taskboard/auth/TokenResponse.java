package it.massi.taskboard.auth;

/**
 * The JSON answer to a login or a refresh.
 * <p>
 * The refresh token is not here: it travels in an HttpOnly cookie ({@link RefreshTokenCookie}),
 * so the JavaScript of the page never sees it.
 *
 * @param accessToken the JWT to send as {@code Authorization: Bearer ...} with every request;
 *                    the frontend keeps it in memory only
 * @param tokenType   always {@code "Bearer"}
 * @param expiresIn   seconds until the access token expires
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}

package it.massi.taskboard.auth;

/**
 * The two tokens produced by a login or a refresh, before the controller splits them:
 * the access token goes into the JSON body, the refresh token into a cookie.
 *
 * @param accessToken  the JWT
 * @param expiresIn    seconds until the access token expires
 * @param refreshToken the new refresh token, in clear (only its hash is in the database)
 */
public record AuthTokens(String accessToken, long expiresIn, String refreshToken) {

    /**
     * The part that goes into the JSON body.
     *
     * @return the access token and its duration
     */
    public TokenResponse body() {
        return new TokenResponse(accessToken, "Bearer", expiresIn);
    }
}

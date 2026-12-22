package it.massi.taskboard.auth;

/** The controller puts the access token in the JSON body and the refresh token in a cookie. */
public record AuthTokens(String accessToken, long expiresIn, String refreshToken) {

    public TokenResponse body() {
        return new TokenResponse(accessToken, "Bearer", expiresIn);
    }
}

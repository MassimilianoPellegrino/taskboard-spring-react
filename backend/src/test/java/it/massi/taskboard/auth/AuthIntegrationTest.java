package it.massi.taskboard.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import it.massi.taskboard.AbstractIntegrationTest;
import jakarta.servlet.http.Cookie;
import it.massi.taskboard.user.AppUser;
import it.massi.taskboard.user.Role;
import it.massi.taskboard.user.UserRepository;

/**
 * Registration, login, refresh tokens, logout and roles, through the real HTTP API.
 */
class AuthIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    UserRepository userRepository;

    // --- register ---

    @Test
    void registerReturns201WithoutThePasswordAndSavesOnlyAHash() {
        assertThat(mvc.post().uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username": "alice", "password": "%s"}
                        """.formatted(PASSWORD)))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .isStrictlyEqualTo("""
                        {"id": 1, "username": "alice", "role": "USER"}
                        """);

        String saved = jdbc.queryForObject("SELECT password_hash FROM users WHERE username = 'alice'", String.class);
        assertThat(saved).startsWith("$2a$10$").doesNotContain(PASSWORD);
    }

    @Test
    void registerWithATakenUsernameReturns409() {
        register("alice");

        assertThat(mvc.post().uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username": "alice", "password": "another-password"}
                        """))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .extractingPath("$.detail").isEqualTo("Username 'alice' is already taken");
    }

    @Test
    void registerWithInvalidFieldsReturns400WithEveryField() {
        assertThat(mvc.post().uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username": "al ice!", "password": "short"}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"errors": {
                           "username": "Username can contain only letters, digits, dot, underscore and hyphen",
                           "password": "Password must be at least 8 characters"}}
                        """);
    }

    /**
     * 40 characters, but 80 bytes: {@code @Size} would let it through, and BCrypt would throw (500).
     */
    @Test
    void registerWithAPasswordLongerThan72BytesReturns400() {
        String password = "è".repeat(40);

        assertThat(mvc.post().uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username": "alice", "password": "%s"}
                        """.formatted(password)))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.errors.password").isEqualTo("Password is too long (at most 72 bytes)");
    }

    /**
     * Mass assignment: a "role" in the body must not make anyone an admin.
     * {@code RegisterRequest} has no such field, so it is ignored.
     */
    @Test
    void aRoleInTheRegistrationBodyIsIgnored() {
        assertThat(mvc.post().uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username": "mallory", "password": "%s", "role": "ADMIN"}
                        """.formatted(PASSWORD)))
                .hasStatus(HttpStatus.CREATED)
                .bodyJson()
                .extractingPath("$.role").isEqualTo("USER");
    }

    // --- login ---

    @Test
    void wrongPasswordAndUnknownUserGetTheSame401() {
        register("alice");

        for (String username : new String[] {"alice", "nobody"}) {
            assertThat(mvc.post().uri("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("""
                            {"username": "%s", "password": "wrong-password"}
                            """.formatted(username)))
                    .hasStatus(HttpStatus.UNAUTHORIZED)
                    .bodyJson()
                    .extractingPath("$.detail").isEqualTo("Invalid username or password");
        }
    }

    @Test
    void loginGivesAnAccessTokenThatOpensTheApi() {
        Long id = register("alice");
        Tokens tokens = login("alice");

        assertThat(mvc.get().uri("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(tokens.accessToken())))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"id": %d, "username": "alice", "role": "USER"}
                        """.formatted(id));
    }

    /**
     * The payload is readable by anyone: check that it holds only what it should.
     */
    @Test
    void theAccessTokenContainsIdUsernameAndRolesAndNothingElse() {
        Long id = register("alice");
        String[] parts = login("alice").accessToken().split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);

        assertThat(payload)
                .contains("\"sub\":\"" + id + "\"", "\"username\":\"alice\"", "\"roles\":[\"USER\"]",
                        "\"iss\":\"taskboard\"")
                .doesNotContain("password", "$2a$");
    }

    /**
     * The refresh token is never in the body: only in an HttpOnly cookie, sent only to /api/auth,
     * never by other sites, only over HTTPS (or to localhost).
     */
    @Test
    void loginPutsTheRefreshTokenInASafeCookieAndNotInTheBody() {
        register("alice");

        MvcTestResult result = mvc.post().uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username": "alice", "password": "%s"}
                        """.formatted(PASSWORD))
                .exchange();

        assertThat(result).hasStatusOk()
                .bodyJson()
                .doesNotHavePath("$.refreshToken")
                .isLenientlyEqualTo("""
                        {"tokenType": "Bearer", "expiresIn": 900}
                        """);
        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE))
                .startsWith("refresh_token=")
                .contains("Path=/api/auth", "Max-Age=604800", "Secure", "HttpOnly", "SameSite=Strict");
    }

    // --- refresh ---

    @Test
    void refreshWithoutTheCookieReturns401() {
        String csrf = csrfToken();

        assertThat(mvc.post().uri("/api/auth/refresh")
                .cookie(new Cookie(XSRF_COOKIE, csrf))
                .header(XSRF_HEADER, csrf))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    /**
     * CSRF: the browser would send the refresh token cookie also with a request forged by another site.
     * Without the header (which that site cannot write) the request stops at the filters,
     * and the token is not used: it still works afterwards.
     */
    @Test
    void refreshWithoutTheCsrfHeaderReturns403AndDoesNotUseTheToken() {
        register("alice");
        Tokens tokens = login("alice");

        assertThat(mvc.post().uri("/api/auth/refresh")
                .cookie(new Cookie(REFRESH_COOKIE, tokens.refreshToken())))
                .hasStatus(HttpStatus.FORBIDDEN);

        assertThat(refresh(tokens.refreshToken())).hasStatusOk();
    }

    @Test
    void refreshWithAWrongCsrfHeaderReturns403() {
        register("alice");
        Tokens tokens = login("alice");
        String csrf = csrfToken();

        assertThat(mvc.post().uri("/api/auth/refresh")
                .cookie(new Cookie(REFRESH_COOKIE, tokens.refreshToken()), new Cookie(XSRF_COOKIE, csrf))
                .header(XSRF_HEADER, "forged-value"))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void logoutWithoutTheCsrfHeaderReturns403() {
        register("alice");
        Tokens tokens = login("alice");

        assertThat(mvc.post().uri("/api/auth/logout")
                .cookie(new Cookie(REFRESH_COOKIE, tokens.refreshToken())))
                .hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    void refreshGivesANewPairThatWorks() {
        register("alice");
        Tokens first = login("alice");

        MvcTestResult result = refresh(first.refreshToken());

        assertThat(result).hasStatusOk();
        Tokens second = tokens(result);
        assertThat(second.refreshToken()).isNotEqualTo(first.refreshToken());
        assertThat(mvc.get().uri("/api/projects").header(HttpHeaders.AUTHORIZATION, bearer(second.accessToken())))
                .hasStatusOk();
    }

    /**
     * Rotation with reuse detection. The second use of the first token means a copy exists:
     * the whole family is revoked, so the newest token stops working too.
     * <p>
     * The last check also guards the {@code noRollbackFor} of {@code AuthService.refresh}:
     * without it the revocation would be rolled back together with the exception,
     * and the newest token would still work.
     */
    @Test
    void reusingARefreshTokenRevokesTheWholeFamily() {
        register("alice");
        Tokens first = login("alice");
        Tokens second = tokens(refresh(first.refreshToken()));

        assertThat(refresh(first.refreshToken()))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson()
                .extractingPath("$.detail").isEqualTo("Invalid refresh token");

        assertThat(refresh(second.refreshToken())).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void anUnknownRefreshTokenReturns401() {
        assertThat(refresh("not-a-real-token")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    /**
     * Only the hash of the refresh tokens is in the database.
     */
    @Test
    void refreshTokensAreStoredOnlyAsHashes() {
        register("alice");
        Tokens tokens = login("alice");

        String saved = jdbc.queryForObject("SELECT token_hash FROM refresh_tokens", String.class);
        assertThat(saved).hasSize(64).isNotEqualTo(tokens.refreshToken());
    }

    // --- logout ---

    /**
     * After logout the refresh token is dead. The access token, instead, still works until it expires:
     * it is stateless, the server has nothing to cancel. This is the known limit of JWT.
     */
    @Test
    void logoutRevokesTheRefreshTokenButNotTheAccessToken() {
        register("alice");
        Tokens tokens = login("alice");

        MvcTestResult result = logout(tokens.refreshToken());

        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        // the browser is told to delete the cookie: same name and path, expired
        assertThat(result.getResponse().getHeader(HttpHeaders.SET_COOKIE))
                .startsWith("refresh_token=;").contains("Max-Age=0", "Path=/api/auth");

        assertThat(refresh(tokens.refreshToken())).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/api/projects").header(HttpHeaders.AUTHORIZATION, bearer(tokens.accessToken())))
                .hasStatusOk();
    }

    // --- roles ---

    /**
     * The role in the token is a photograph: a promotion counts only from the next token,
     * and the refresh reads the role again from the database.
     */
    @Test
    void theAdminEndpointsAreOnlyForAdminsAndAPromotionCountsFromTheNextToken() {
        register("alice");
        Tokens tokens = login("alice");
        assertThat(mvc.get().uri("/api/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(tokens.accessToken())))
                .hasStatus(HttpStatus.FORBIDDEN);

        AppUser alice = userRepository.findByUsername("alice").orElseThrow();
        alice.changeRole(Role.ADMIN);
        userRepository.save(alice);

        assertThat(mvc.get().uri("/api/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(tokens.accessToken())))
                .hasStatus(HttpStatus.FORBIDDEN);

        Tokens refreshed = tokens(refresh(tokens.refreshToken()));
        assertThat(mvc.get().uri("/api/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(refreshed.accessToken())))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        [{"username": "alice", "role": "ADMIN"}]
                        """);
    }
}

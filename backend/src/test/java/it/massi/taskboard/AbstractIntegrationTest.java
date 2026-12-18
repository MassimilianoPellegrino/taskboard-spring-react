package it.massi.taskboard;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.UnsupportedEncodingException;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.testcontainers.postgresql.PostgreSQLContainer;

import jakarta.servlet.http.Cookie;

import com.jayway.jsonpath.JsonPath;

/**
 * The base of the integration tests: the whole application, nothing replaced,
 * real security included, on a throwaway PostgreSQL.
 * <p>
 * <b>One container for all the integration test classes</b> ("singleton container"): started once
 * in the static block, stopped by Testcontainers when the JVM ends. Not {@code @Container}: that
 * would stop it at the end of each class, while Spring reuses the same application context
 * (and its connection pool) for the next class. One context and one database: much faster.
 * <p>
 * {@code @SpringBootTest} does NOT roll back after each test: the tables are emptied before each one.
 * The helper methods go through the real HTTP API, as a client would: register, log in, create.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    protected static final String PASSWORD = "correct-horse-battery";

    /** The cookie with the refresh token. */
    protected static final String REFRESH_COOKIE = "refresh_token";

    /** The cookie and the header of the CSRF token (Spring Security's names). */
    protected static final String XSRF_COOKIE = "XSRF-TOKEN";
    protected static final String XSRF_HEADER = "X-XSRF-TOKEN";

    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17");

    static {
        postgres.start();
    }

    @Autowired
    protected MockMvcTester mvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @BeforeEach
    void emptyTheTables() {
        // TRUNCATE empties them all at once; CASCADE because they point to each other;
        // RESTART IDENTITY starts the ids from 1 again
        jdbc.execute("TRUNCATE refresh_tokens, tasks, projects, users RESTART IDENTITY CASCADE");
    }

    /** An access token and a refresh token, as returned by login and refresh. */
    protected record Tokens(String accessToken, String refreshToken) {
    }

    /**
     * Registers a user with {@link #PASSWORD}.
     *
     * @param username the username
     * @return the id of the new user
     */
    protected Long register(String username) {
        MvcTestResult result = mvc.post().uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username": "%s", "password": "%s"}
                        """.formatted(username, PASSWORD))
                .exchange();
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return ((Number) JsonPath.read(body(result), "$.id")).longValue();
    }

    /**
     * Logs in with {@link #PASSWORD}.
     *
     * @param username the username
     * @return the tokens
     */
    protected Tokens login(String username) {
        MvcTestResult result = mvc.post().uri("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"username": "%s", "password": "%s"}
                        """.formatted(username, PASSWORD))
                .exchange();
        assertThat(result).hasStatusOk();
        return tokens(result);
    }

    /**
     * Registers a user and logs in.
     *
     * @param username the username
     * @return the access token
     */
    protected String accessTokenOfNewUser(String username) {
        register(username);
        return login(username).accessToken();
    }

    /**
     * Gets a CSRF token, as the frontend does: {@code GET /api/auth/csrf}, then the value
     * of the {@code XSRF-TOKEN} cookie it sets.
     *
     * @return the token, to send both as the cookie and as the {@code X-XSRF-TOKEN} header
     */
    protected String csrfToken() {
        MvcTestResult result = mvc.get().uri("/api/auth/csrf").exchange();
        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        Cookie cookie = result.getResponse().getCookie(XSRF_COOKIE);
        assertThat(cookie).as("XSRF-TOKEN cookie").isNotNull();
        return cookie.getValue();
    }

    /**
     * Asks for a new pair of tokens, as a browser would: the refresh token in its cookie,
     * the CSRF token in its cookie and in the header.
     *
     * @param refreshToken the refresh token to exchange
     * @return the result, to check its status
     */
    protected MvcTestResult refresh(String refreshToken) {
        String csrf = csrfToken();
        return mvc.post().uri("/api/auth/refresh")
                .cookie(new Cookie(REFRESH_COOKIE, refreshToken), new Cookie(XSRF_COOKIE, csrf))
                .header(XSRF_HEADER, csrf)
                .exchange();
    }

    /**
     * Logs out, as a browser would.
     *
     * @param refreshToken the refresh token in the cookie
     * @return the result, to check its status
     */
    protected MvcTestResult logout(String refreshToken) {
        String csrf = csrfToken();
        return mvc.post().uri("/api/auth/logout")
                .cookie(new Cookie(REFRESH_COOKIE, refreshToken), new Cookie(XSRF_COOKIE, csrf))
                .header(XSRF_HEADER, csrf)
                .exchange();
    }

    /**
     * Creates a project for the user of the token.
     *
     * @param accessToken the token
     * @param name        the name of the project
     * @return the id of the new project
     */
    protected Long createProject(String accessToken, String name) {
        MvcTestResult result = mvc.post().uri("/api/projects")
                .header(HttpHeaders.AUTHORIZATION, bearer(accessToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "%s"}
                        """.formatted(name))
                .exchange();
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return ((Number) JsonPath.read(body(result), "$.id")).longValue();
    }

    /**
     * Creates a task in a project, for the user of the token.
     *
     * @param accessToken the token
     * @param title       the title of the task
     * @param projectId   the project
     * @return the id of the new task
     */
    protected Long createTask(String accessToken, String title, Long projectId) {
        MvcTestResult result = mvc.post().uri("/api/tasks")
                .header(HttpHeaders.AUTHORIZATION, bearer(accessToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "%s", "projectId": %d}
                        """.formatted(title, projectId))
                .exchange();
        assertThat(result).hasStatus(HttpStatus.CREATED);
        return ((Number) JsonPath.read(body(result), "$.id")).longValue();
    }

    /**
     * The value of the {@code Authorization} header for a token.
     *
     * @param accessToken the token
     * @return {@code "Bearer " + token}
     */
    protected static String bearer(String accessToken) {
        return "Bearer " + accessToken;
    }

    /**
     * Reads the tokens from a login or refresh response: the access token from the body,
     * the refresh token from its cookie.
     *
     * @param result the response
     * @return the tokens
     */
    protected static Tokens tokens(MvcTestResult result) {
        Cookie cookie = result.getResponse().getCookie(REFRESH_COOKIE);
        assertThat(cookie).as("refresh token cookie").isNotNull();
        return new Tokens(JsonPath.read(body(result), "$.accessToken"), cookie.getValue());
    }

    /**
     * The body of a response, as text.
     *
     * @param result the response
     * @return the body
     */
    protected static String body(MvcTestResult result) {
        try {
            return result.getResponse().getContentAsString();
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}

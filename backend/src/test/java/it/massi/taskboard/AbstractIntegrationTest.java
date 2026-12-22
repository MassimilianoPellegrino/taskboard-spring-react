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
 * The whole application, real security included, on a throwaway PostgreSQL.
 * <p>
 * One container for all the integration test classes, and not {@code @Container}: that would stop it at the
 * end of each class, while Spring reuses the same application context for the next one.
 * <p>
 * {@code @SpringBootTest} does not roll back: the tables are emptied before each test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    protected static final String PASSWORD = "correct-horse-battery";

    protected static final String REFRESH_COOKIE = "refresh_token";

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
        jdbc.execute("TRUNCATE refresh_tokens, tasks, projects, users RESTART IDENTITY CASCADE");
    }

    protected record Tokens(String accessToken, String refreshToken) {
    }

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

    protected String accessTokenOfNewUser(String username) {
        register(username);
        return login(username).accessToken();
    }

    /** Gets a CSRF token as the frontend does, from the cookie set by {@code GET /api/auth/csrf}. */
    protected String csrfToken() {
        MvcTestResult result = mvc.get().uri("/api/auth/csrf").exchange();
        assertThat(result).hasStatus(HttpStatus.NO_CONTENT);
        Cookie cookie = result.getResponse().getCookie(XSRF_COOKIE);
        assertThat(cookie).as("XSRF-TOKEN cookie").isNotNull();
        return cookie.getValue();
    }

    /** As a browser would: both tokens in their cookies, and the CSRF token also in the header. */
    protected MvcTestResult refresh(String refreshToken) {
        String csrf = csrfToken();
        return mvc.post().uri("/api/auth/refresh")
                .cookie(new Cookie(REFRESH_COOKIE, refreshToken), new Cookie(XSRF_COOKIE, csrf))
                .header(XSRF_HEADER, csrf)
                .exchange();
    }

    protected MvcTestResult logout(String refreshToken) {
        String csrf = csrfToken();
        return mvc.post().uri("/api/auth/logout")
                .cookie(new Cookie(REFRESH_COOKIE, refreshToken), new Cookie(XSRF_COOKIE, csrf))
                .header(XSRF_HEADER, csrf)
                .exchange();
    }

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

    protected static String bearer(String accessToken) {
        return "Bearer " + accessToken;
    }

    protected static Tokens tokens(MvcTestResult result) {
        Cookie cookie = result.getResponse().getCookie(REFRESH_COOKIE);
        assertThat(cookie).as("refresh token cookie").isNotNull();
        return new Tokens(JsonPath.read(body(result), "$.accessToken"), cookie.getValue());
    }

    protected static String body(MvcTestResult result) {
        try {
            return result.getResponse().getContentAsString();
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}

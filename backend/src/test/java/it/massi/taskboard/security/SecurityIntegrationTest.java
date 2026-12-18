package it.massi.taskboard.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

import it.massi.taskboard.AbstractIntegrationTest;

/**
 * The filter chain: requests without a valid token, and CORS.
 * Here the 401s come from the filters, before any controller: no {@code ProblemDetail} body.
 */
class SecurityIntegrationTest extends AbstractIntegrationTest {

    @Test
    void withoutATokenReturns401() {
        assertThat(mvc.get().uri("/api/projects"))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .containsHeader(HttpHeaders.WWW_AUTHENTICATE);
    }

    @Test
    void aMalformedTokenReturns401() {
        assertThat(mvc.get().uri("/api/projects").header(HttpHeaders.AUTHORIZATION, "Bearer abc"))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    /**
     * Change the {@code sub} of a real token from one user to another: the signature no longer matches.
     */
    @Test
    void aTokenWithAChangedPayloadReturns401() {
        String token = accessTokenOfNewUser("alice");
        String[] parts = token.split("\\.");
        String payload = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
        String forged = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(payload.replace("\"sub\":\"1\"", "\"sub\":\"2\"").getBytes(StandardCharsets.UTF_8));

        assertThat(mvc.get().uri("/api/projects")
                .header(HttpHeaders.AUTHORIZATION, bearer(parts[0] + "." + forged + "." + parts[2])))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    /**
     * The historical JWT flaw: a token "signed with no algorithm". Only HS256 is accepted.
     */
    @Test
    void aTokenWithAlgNoneReturns401() {
        String token = accessTokenOfNewUser("alice");
        String payload = token.split("\\.")[1];
        String header = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8));

        assertThat(mvc.get().uri("/api/projects").header(HttpHeaders.AUTHORIZATION, bearer(header + "." + payload + ".")))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void thePreflightOfTheFrontendIsAccepted() {
        assertThat(mvc.options().uri("/api/projects")
                .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .hasStatusOk()
                .hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173");
    }

    @Test
    void thePreflightOfAnotherOriginIsRefused() {
        assertThat(mvc.options().uri("/api/projects")
                .header(HttpHeaders.ORIGIN, "http://evil.example")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .hasStatus(HttpStatus.FORBIDDEN)
                .doesNotContainHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }
}

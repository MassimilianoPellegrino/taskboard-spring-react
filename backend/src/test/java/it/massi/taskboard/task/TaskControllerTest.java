package it.massi.taskboard.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import it.massi.taskboard.error.InvalidReferenceException;
import it.massi.taskboard.error.InvalidSortException;
import it.massi.taskboard.project.ProjectResponse;
import it.massi.taskboard.security.SecurityConfig;

/**
 * Tests of the HTTP contract of {@link TaskController}: URLs, JSON, status codes,
 * {@code @Valid}, the error responses of {@code GlobalExceptionHandler}, and security.
 * <p>
 * {@code @WebMvcTest} starts only the web part of Spring: {@link TaskService} is replaced by a mock.
 * <ul>
 *   <li>{@code @Import(SecurityConfig.class)}: the slice does not scan {@code @Configuration} classes,
 *       so without it the default security would apply (with CSRF, and every POST would get 403).</li>
 *   <li>{@code @ActiveProfiles("test")}: the JWT key of {@code application-test.yml}, no {@code .env}.</li>
 *   <li>{@code jwt()}: makes the request look as if it carried a valid access token,
 *       without creating or signing one. The {@code sub} is the id {@code @CurrentUserId} reads.</li>
 * </ul>
 */
@WebMvcTest(TaskController.class)
@Import(SecurityConfig.class)
@ActiveProfiles("test")
class TaskControllerTest {

    private static final Long ALICE = 1L;

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    TaskService service;

    private static JwtRequestPostProcessor alice() {
        return jwt().jwt(token -> token.subject(ALICE.toString()));
    }

    private static TaskResponse task(Long id, String title, boolean completed) {
        return new TaskResponse(id, title, completed, new ProjectResponse(3L, "Move house"));
    }

    // --- security ---

    @Test
    void withoutATokenReturns401AndNeverCallsTheService() {
        assertThat(mvc.get().uri("/api/tasks"))
                .hasStatus(HttpStatus.UNAUTHORIZED);

        then(service).shouldHaveNoInteractions();
    }

    @Test
    void theUserOfTheTokenIsPassedToTheService() {
        given(service.findById(1L, ALICE)).willReturn(task(1L, "Pack boxes", false));

        assertThat(mvc.get().uri("/api/tasks/1").with(alice()))
                .hasStatusOk();

        then(service).should().findById(1L, ALICE);
    }

    // --- GET /api/tasks/{id} ---

    @Test
    void getExistingTaskReturnsItAsJson() {
        given(service.findById(1L, ALICE)).willReturn(task(1L, "Pack boxes", false));

        assertThat(mvc.get().uri("/api/tasks/1").with(alice()))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"id": 1, "title": "Pack boxes", "completed": false,
                         "project": {"id": 3, "name": "Move house"}}
                        """);
    }

    @Test
    void getUnknownTaskReturns404ProblemDetail() {
        given(service.findById(99L, ALICE)).willThrow(new TaskNotFoundException(99L));

        assertThat(mvc.get().uri("/api/tasks/99").with(alice()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.detail").isEqualTo("Task 99 not found");
    }

    @Test
    void getWithAnIdThatIsNotANumberReturns400() {
        assertThat(mvc.get().uri("/api/tasks/abc").with(alice()))
                .hasStatus(HttpStatus.BAD_REQUEST);

        then(service).shouldHaveNoInteractions();
    }

    // --- GET /api/tasks ---

    @Test
    void listReturnsThePageInsideContentAndPage() {
        Pageable pageable = PageRequest.of(0, 10);
        given(service.findAll(eq(ALICE), any(), any(Pageable.class))).willReturn(new PageImpl<>(
                List.of(task(1L, "Buy milk", false)), pageable, 1));

        assertThat(mvc.get().uri("/api/tasks").with(alice()))
                .hasStatusOk()
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"content": [{"id": 1, "title": "Buy milk"}],
                         "page": {"size": 10, "number": 0, "totalElements": 1, "totalPages": 1}}
                        """);
    }

    @Test
    void listWithAForbiddenSortReturns400() {
        given(service.findAll(eq(ALICE), any(), any(Pageable.class)))
                .willThrow(new InvalidSortException("password"));

        assertThat(mvc.get().uri("/api/tasks").param("sort", "password").with(alice()))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.detail").isEqualTo("Cannot sort by 'password'");
    }

    // --- POST /api/tasks ---

    @Test
    void createReturns201WithLocation() {
        given(service.create("Pack boxes", 3L, ALICE)).willReturn(task(7L, "Pack boxes", false));

        assertThat(mvc.post().uri("/api/tasks").with(alice())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "Pack boxes", "projectId": 3}
                        """))
                .hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "/api/tasks/7")
                .bodyJson()
                .extractingPath("$.id").isEqualTo(7);
    }

    @Test
    void createWithBlankTitleReturns400AndNeverCallsTheService() {
        assertThat(mvc.post().uri("/api/tasks").with(alice())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "   ", "projectId": 3}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.errors.title").isEqualTo("Title is required");

        then(service).should(never()).create(anyString(), any(), anyLong());
    }

    @Test
    void createWithoutProjectReturns400() {
        assertThat(mvc.post().uri("/api/tasks").with(alice())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "Buy milk"}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .extractingPath("$.errors.projectId").isEqualTo("Project id is required");
    }

    @Test
    void createWithTwoInvalidFieldsReportsBoth() {
        String longTitle = "x".repeat(201);

        assertThat(mvc.post().uri("/api/tasks").with(alice())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "%s", "projectId": -1}
                        """.formatted(longTitle)))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson()
                .isLenientlyEqualTo("""
                        {"detail": "Some fields are not valid",
                         "errors": {"title": "Title must be at most 200 characters",
                                    "projectId": "Project id must be a positive number"}}
                        """);
    }

    @Test
    void createWithMalformedJsonReturns400() {
        assertThat(mvc.post().uri("/api/tasks").with(alice())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\": "))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON);
    }

    @Test
    void createInAProjectThatIsNotTheUsersReturns422() {
        given(service.create("Pack boxes", 99L, ALICE))
                .willThrow(new InvalidReferenceException("Project 99 does not exist"));

        assertThat(mvc.post().uri("/api/tasks").with(alice())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"title": "Pack boxes", "projectId": 99}
                        """))
                .hasStatus(HttpStatus.UNPROCESSABLE_CONTENT)
                .bodyJson()
                .extractingPath("$.detail").isEqualTo("Project 99 does not exist");
    }

    // --- POST /api/tasks/{id}/complete and DELETE /api/tasks/{id} ---

    @Test
    void completeReturnsTheCompletedTask() {
        given(service.complete(1L, ALICE)).willReturn(task(1L, "Buy milk", true));

        assertThat(mvc.post().uri("/api/tasks/1/complete").with(alice()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.completed").isEqualTo(true);
    }

    @Test
    void deleteReturns204WithoutBody() {
        assertThat(mvc.delete().uri("/api/tasks/1").with(alice()))
                .hasStatus(HttpStatus.NO_CONTENT)
                .body().isEmpty();

        then(service).should().deleteById(1L, ALICE);
    }

    @Test
    void deleteUnknownTaskReturns404() {
        // deleteById returns void, so the stubbing starts with the answer: willThrow(...).given(mock)
        willThrow(new TaskNotFoundException(99L)).given(service).deleteById(99L, ALICE);

        assertThat(mvc.delete().uri("/api/tasks/99").with(alice()))
                .hasStatus(HttpStatus.NOT_FOUND);
    }
}

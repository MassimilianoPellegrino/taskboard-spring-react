package it.massi.taskboard.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import it.massi.taskboard.error.InvalidReferenceException;
import it.massi.taskboard.error.InvalidSortException;
import it.massi.taskboard.project.Project;
import it.massi.taskboard.project.ProjectNotFoundException;
import it.massi.taskboard.project.ProjectRepository;
import it.massi.taskboard.user.AppUser;
import it.massi.taskboard.user.Role;

/**
 * The service always passes the owner to the repository. That the queries really filter by owner is checked
 * on a real database, in {@code OwnershipIntegrationTest}.
 */
@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    private static final Long ALICE = 1L;

    @Mock
    TaskRepository taskRepository;

    @Mock
    ProjectRepository projectRepository;

    @InjectMocks
    TaskService service;

    @Captor
    ArgumentCaptor<Task> savedTask;

    @Captor
    ArgumentCaptor<Pageable> usedPageable;

    private final Project project = new Project("Move house", new AppUser("alice", "hash", Role.USER));

    // --- create ---

    @Test
    void createInOneOfTheUsersProjectsLinksTheTaskToIt() {
        given(projectRepository.findByIdAndOwnerId(3L, ALICE)).willReturn(Optional.of(project));
        given(taskRepository.save(any(Task.class))).willAnswer(invocation -> invocation.getArgument(0));

        TaskResponse response = service.create("Pack boxes", 3L, ALICE);

        then(taskRepository).should().save(savedTask.capture());
        assertThat(savedTask.getValue().getTitle()).isEqualTo("Pack boxes");
        assertThat(savedTask.getValue().getProject()).isSameAs(project);
        assertThat(response.project().name()).isEqualTo("Move house");
    }

    @Test
    void createInAProjectThatIsNotTheUsersThrowsAndSavesNothing() {
        // the same empty answer whether project 99 does not exist or belongs to someone else
        given(projectRepository.findByIdAndOwnerId(99L, ALICE)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.create("Pack boxes", 99L, ALICE))
                .isInstanceOf(InvalidReferenceException.class)
                .hasMessage("Project 99 does not exist");

        then(taskRepository).should(never()).save(any());
    }

    // --- findById ---

    @Test
    void findUnknownTaskThrowsTaskNotFound() {
        given(taskRepository.findByIdAndProjectOwnerId(99L, ALICE)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(99L, ALICE))
                .isInstanceOf(TaskNotFoundException.class)
                .hasMessage("Task 99 not found");
    }

    // --- findAll: the owner, the filter and the sort whitelist ---

    @Test
    void findAllRejectsAFieldThatIsNotSortable() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("password"));

        assertThatThrownBy(() -> service.findAll(ALICE, null, pageable))
                .isInstanceOf(InvalidSortException.class)
                .hasMessage("Cannot sort by 'password'");

        then(taskRepository).shouldHaveNoInteractions();
    }

    @Test
    void findAllAsksOnlyForTheUsersTasksWithTheIdAsTiebreaker() {
        given(taskRepository.findByProjectOwnerId(eq(ALICE), any(Pageable.class))).willReturn(Page.empty());

        service.findAll(ALICE, null, PageRequest.of(0, 10, Sort.by("title")));

        then(taskRepository).should().findByProjectOwnerId(eq(ALICE), usedPageable.capture());
        assertThat(usedPageable.getValue().getSort()).isEqualTo(Sort.by("title").and(Sort.by("id")));
    }

    @Test
    void findAllWithStateUsesTheFilteredQuery() {
        given(taskRepository.findByProjectOwnerIdAndCompleted(eq(ALICE), eq(true), any(Pageable.class)))
                .willReturn(Page.empty());

        service.findAll(ALICE, true, PageRequest.of(0, 10));

        then(taskRepository).should().findByProjectOwnerIdAndCompleted(eq(ALICE), eq(true), any(Pageable.class));
        then(taskRepository).should(never()).findByProjectOwnerId(anyLong(), any(Pageable.class));
    }

    // --- findByProject ---

    @Test
    void findByAProjectThatIsNotTheUsersThrowsProjectNotFound() {
        given(projectRepository.existsByIdAndOwnerId(99L, ALICE)).willReturn(false);

        assertThatThrownBy(() -> service.findByProject(99L, ALICE, PageRequest.of(0, 10)))
                .isInstanceOf(ProjectNotFoundException.class);

        then(taskRepository).shouldHaveNoInteractions();
    }

    @Test
    void findByOneOfTheUsersProjectsReadsItsTasks() {
        given(projectRepository.existsByIdAndOwnerId(3L, ALICE)).willReturn(true);
        given(taskRepository.findByProjectIdAndProjectOwnerId(eq(3L), eq(ALICE), any(Pageable.class))).willReturn(Page.empty());

        service.findByProject(3L, ALICE, PageRequest.of(0, 10));

        then(taskRepository).should().findByProjectIdAndProjectOwnerId(eq(3L), eq(ALICE), any(Pageable.class));
    }

    // --- deleteById ---

    @Test
    void deleteATaskOfTheUserCallsDeleteById() {
        given(taskRepository.existsByIdAndProjectOwnerId(1L, ALICE)).willReturn(true);

        service.deleteById(1L, ALICE);

        then(taskRepository).should().deleteById(1L);
    }

    @Test
    void deleteATaskThatIsNotTheUsersThrowsAndDeletesNothing() {
        given(taskRepository.existsByIdAndProjectOwnerId(99L, ALICE)).willReturn(false);

        assertThatThrownBy(() -> service.deleteById(99L, ALICE))
                .isInstanceOf(TaskNotFoundException.class);

        then(taskRepository).should(never()).deleteById(any());
    }

    // --- complete ---

    @Test
    void completeMarksTheTaskAsCompleted() {
        given(taskRepository.findByIdAndProjectOwnerId(1L, ALICE))
                .willReturn(Optional.of(new Task("Study Java", project)));

        TaskResponse response = service.complete(1L, ALICE);

        // no save() to verify: the change is written by dirty checking, see TaskboardIntegrationTest
        assertThat(response.completed()).isTrue();
    }

    @Test
    void completeATaskThatIsNotTheUsersThrowsTaskNotFound() {
        given(taskRepository.findByIdAndProjectOwnerId(99L, ALICE)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.complete(99L, ALICE))
                .isInstanceOf(TaskNotFoundException.class);
    }

    // --- reopen ---

    @Test
    void reopenMarksTheTaskAsNotCompleted() {
        Task task = new Task("Study Java", project);
        task.complete();
        given(taskRepository.findByIdAndProjectOwnerId(1L, ALICE)).willReturn(Optional.of(task));

        assertThat(service.reopen(1L, ALICE).completed()).isFalse();
    }

    @Test
    void reopenATaskThatIsNotTheUsersThrowsTaskNotFound() {
        given(taskRepository.findByIdAndProjectOwnerId(99L, ALICE)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.reopen(99L, ALICE))
                .isInstanceOf(TaskNotFoundException.class);
    }
}

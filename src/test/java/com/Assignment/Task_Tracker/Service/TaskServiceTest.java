package com.Assignment.Task_Tracker.Service;

import com.Assignment.Task_Tracker.DTO.CreateTaskRequest;
import com.Assignment.Task_Tracker.DTO.PagedResponse;
import com.Assignment.Task_Tracker.DTO.TaskResponse;
import com.Assignment.Task_Tracker.DTO.UpdateTaskRequest;
import com.Assignment.Task_Tracker.Entity.Task;
import com.Assignment.Task_Tracker.Entity.Team;
import com.Assignment.Task_Tracker.Entity.User;
import com.Assignment.Task_Tracker.Exception.BadRequestException;
import com.Assignment.Task_Tracker.Repository.TaskRepository;
import com.Assignment.Task_Tracker.Repository.TeamRepository;
import com.Assignment.Task_Tracker.Repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock private TaskRepository taskRepository;
    @Mock private UserRepository userRepository;
    @Mock private TeamRepository teamRepository;
    @InjectMocks private TaskService taskService;

    private User owner;
    private User member;
    private User stranger;
    private Team team;
    private Task task;

    @BeforeEach
    void setUp() {
        owner = user("owner");
        member = user("member");
        stranger = user("stranger");
        team = Team.builder().id("team-1").name("Platform").createdBy(owner).build();
        team.getMembers().add(owner);
        team.getMembers().add(member);
        task = Task.builder()
                .id("task-1")
                .title("Fix login bug")
                .team(team)
                .createdBy(owner)
                .status(Task.TaskStatus.OPEN)
                .build();
    }

    private static User user(String id) {
        return User.builder().id(id).username(id).email(id + "@example.com")
                .password("x").firstName("F").lastName("L").build();
    }

    private CreateTaskRequest createRequest() {
        CreateTaskRequest request = new CreateTaskRequest();
        request.setTitle("New task");
        request.setProjectId("team-1");
        return request;
    }

    // ---- create ----

    @Test
    void createTask_byTeamMember_savesOpenTask() {
        when(userRepository.findById("member")).thenReturn(Optional.of(member));
        when(teamRepository.findById("team-1")).thenReturn(Optional.of(team));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        TaskResponse response = taskService.createTask("member", createRequest());

        assertEquals("New task", response.getTitle());
        assertEquals("OPEN", response.getStatus());
        assertEquals("MEDIUM", response.getPriority());
    }

    @Test
    void createTask_byNonMember_isForbidden() {
        when(userRepository.findById("stranger")).thenReturn(Optional.of(stranger));
        when(teamRepository.findById("team-1")).thenReturn(Optional.of(team));

        assertThrows(SecurityException.class, () -> taskService.createTask("stranger", createRequest()));
        verify(taskRepository, never()).save(any(Task.class));
    }

    // ---- read ----

    @Test
    void getTaskById_byTeamMember_returnsTask() {
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));

        assertEquals("task-1", taskService.getTaskById("task-1", "member").getId());
    }

    @Test
    void getTaskById_byNonMember_isForbidden() {
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));

        assertThrows(SecurityException.class, () -> taskService.getTaskById("task-1", "stranger"));
    }

    @Test
    void getAllTasks_withoutFilters_returnsPagedResponse() {
        Pageable pageable = PageRequest.of(0, 10);
        when(taskRepository.findVisible("member", pageable))
                .thenReturn(new PageImpl<>(List.of(task), pageable, 1));

        PagedResponse<TaskResponse> result = taskService.getAllTasks("member", null, null, pageable);

        assertEquals(1, result.totalElements());
        assertEquals(1, result.content().size());
        assertEquals(0, result.page());
        assertEquals(10, result.size());
    }

    @Test
    void getAllTasks_withStatus_usesStatusQuery() {
        Pageable pageable = PageRequest.of(0, 10);
        when(taskRepository.findVisibleByStatus("member", Task.TaskStatus.OPEN, pageable))
                .thenReturn(new PageImpl<>(List.of(task), pageable, 1));

        PagedResponse<TaskResponse> result = taskService.getAllTasks("member", "open", null, pageable);

        assertEquals(1, result.content().size());
        verify(taskRepository, never()).findVisible(any(), any());
    }

    @Test
    void getAllTasks_withSearch_usesSearchQuery() {
        Pageable pageable = PageRequest.of(0, 10);
        when(taskRepository.searchVisible("member", "login", pageable))
                .thenReturn(new PageImpl<>(List.of(task), pageable, 1));

        PagedResponse<TaskResponse> result = taskService.getAllTasks("member", null, " login ", pageable);

        assertEquals("Fix login bug", result.content().get(0).getTitle());
    }

    @Test
    void getAllTasks_withInvalidStatus_throwsBadRequest() {
        assertThrows(BadRequestException.class,
                () -> taskService.getAllTasks("member", "NOT_A_STATUS", null, PageRequest.of(0, 10)));
    }

    // ---- update ----

    @Test
    void updateTask_byUnrelatedUser_isForbidden() {
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(userRepository.findById("member")).thenReturn(Optional.of(member));

        UpdateTaskRequest request = new UpdateTaskRequest();
        request.setTitle("Hijacked");

        assertThrows(SecurityException.class, () -> taskService.updateTask("task-1", "member", request));
        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void updateTask_byCreator_updatesTitle() {
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(userRepository.findById("owner")).thenReturn(Optional.of(owner));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateTaskRequest request = new UpdateTaskRequest();
        request.setTitle("  Renamed  ");

        assertEquals("Renamed", taskService.updateTask("task-1", "owner", request).getTitle());
    }

    @Test
    void updateTaskStatus_byAssignee_succeeds() {
        task.setAssignedTo(member);
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(userRepository.findById("member")).thenReturn(Optional.of(member));
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));

        assertEquals("DONE", taskService.updateTaskStatus("task-1", "done", "member").getStatus());
    }

    @Test
    void updateTaskStatus_byNonAssigneeNonOwner_isForbidden() {
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(userRepository.findById("member")).thenReturn(Optional.of(member));

        assertThrows(SecurityException.class, () -> taskService.updateTaskStatus("task-1", "DONE", "member"));
    }

    @Test
    void updateTaskStatus_withInvalidStatus_throwsBadRequest() {
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(userRepository.findById("owner")).thenReturn(Optional.of(owner));

        assertThrows(BadRequestException.class, () -> taskService.updateTaskStatus("task-1", "bogus", "owner"));
    }

    // ---- assign / delete ----

    @Test
    void assignTask_byNonCreator_isForbidden() {
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(userRepository.findById("member")).thenReturn(Optional.of(member));

        assertThrows(SecurityException.class, () -> taskService.assignTask("task-1", "owner", "member"));
    }

    @Test
    void assignTask_toNonTeamMember_throwsIllegalState() {
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(userRepository.findById("owner")).thenReturn(Optional.of(owner));
        when(userRepository.findById("stranger")).thenReturn(Optional.of(stranger));

        assertThrows(IllegalStateException.class, () -> taskService.assignTask("task-1", "stranger", "owner"));
    }

    @Test
    void deleteTask_byNonOwner_isForbidden() {
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(userRepository.findById("member")).thenReturn(Optional.of(member));

        assertThrows(SecurityException.class, () -> taskService.deleteTask("task-1", "member"));
        verify(taskRepository, never()).delete(any(Task.class));
    }

    @Test
    void deleteTask_byCreator_deletesTask() {
        when(taskRepository.findById("task-1")).thenReturn(Optional.of(task));
        when(userRepository.findById("owner")).thenReturn(Optional.of(owner));

        taskService.deleteTask("task-1", "owner");

        verify(taskRepository).delete(task);
    }
}

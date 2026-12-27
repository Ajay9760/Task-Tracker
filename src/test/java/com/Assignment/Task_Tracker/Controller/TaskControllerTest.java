package com.Assignment.Task_Tracker.Controller;

import com.Assignment.Task_Tracker.DTO.CreateTaskRequest;
import com.Assignment.Task_Tracker.DTO.PagedResponse;
import com.Assignment.Task_Tracker.DTO.TaskResponse;
import com.Assignment.Task_Tracker.Security.JwtUtil;
import com.Assignment.Task_Tracker.Service.TaskService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TaskController.class)
@WithMockUser(username = "user-1")
class TaskControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @MockitoBean private TaskService taskService;
    @MockitoBean private JwtUtil jwtUtil;

    private TaskResponse sampleTask() {
        return TaskResponse.builder()
                .id("task-1").title("Test Task").status("OPEN").priority("MEDIUM")
                .teamId("team-1").teamName("Platform").build();
    }

    @Test
    void getAllTasks_returnsPagedResponseForTheAuthenticatedUser() throws Exception {
        PagedResponse<TaskResponse> page = new PagedResponse<>(List.of(sampleTask()), 0, 20, 1, 1);
        when(taskService.getAllTasks(eq("user-1"), isNull(), isNull(), any(Pageable.class))).thenReturn(page);

        mockMvc.perform(get("/api/v1/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].title").value("Test Task"));
    }

    @Test
    void getAllTasks_clampsPageSizeAndPassesFilters() throws Exception {
        when(taskService.getAllTasks(eq("user-1"), eq("OPEN"), eq("bug"), any(Pageable.class)))
                .thenReturn(new PagedResponse<>(List.of(), 2, 100, 0, 0));

        mockMvc.perform(get("/api/v1/tasks")
                        .param("status", "OPEN").param("search", "bug")
                        .param("page", "2").param("size", "1000"))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(taskService).getAllTasks(eq("user-1"), eq("OPEN"), eq("bug"), captor.capture());
        assertEquals(100, captor.getValue().getPageSize());
        assertEquals(2, captor.getValue().getPageNumber());
    }

    @Test
    void getTask_returnsTask() throws Exception {
        when(taskService.getTaskById("task-1", "user-1")).thenReturn(sampleTask());

        mockMvc.perform(get("/api/v1/tasks/task-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("task-1"));
    }

    @Test
    void getTask_whenNotATeamMember_returnsForbidden() throws Exception {
        when(taskService.getTaskById("task-1", "user-1")).thenThrow(new SecurityException("not a member"));

        mockMvc.perform(get("/api/v1/tasks/task-1"))
                .andExpect(status().isForbidden());
    }

    @Test
    void createTask_withValidBody_returnsCreated() throws Exception {
        when(taskService.createTask(eq("user-1"), any(CreateTaskRequest.class))).thenReturn(sampleTask());

        CreateTaskRequest request = new CreateTaskRequest();
        request.setTitle("Test Task");
        request.setProjectId("team-1");

        mockMvc.perform(post("/api/v1/tasks").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("task-1"));
    }

    @Test
    void createTask_withoutTitle_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/tasks").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":\"team-1\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateStatus_usesAuthenticatedUserNotRequestBody() throws Exception {
        when(taskService.updateTaskStatus("task-1", "DONE", "user-1")).thenReturn(sampleTask());

        mockMvc.perform(patch("/api/v1/tasks/task-1/status").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\",\"currentUserId\":\"attacker\"}"))
                .andExpect(status().isOk());

        verify(taskService).updateTaskStatus("task-1", "DONE", "user-1");
    }

    @Test
    void assignTask_usesAuthenticatedUserNotRequestBody() throws Exception {
        when(taskService.assignTask("task-1", "user-2", "user-1")).thenReturn(sampleTask());

        mockMvc.perform(patch("/api/v1/tasks/task-1/assign").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"user-2\",\"currentUserId\":\"attacker\"}"))
                .andExpect(status().isOk());

        verify(taskService).assignTask("task-1", "user-2", "user-1");
    }

    @Test
    void deleteTask_callsServiceWithAuthenticatedUser() throws Exception {
        mockMvc.perform(delete("/api/v1/tasks/task-1").with(csrf()))
                .andExpect(status().isOk());

        verify(taskService).deleteTask("task-1", "user-1");
    }
}

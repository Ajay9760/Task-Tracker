package com.Assignment.Task_Tracker.Controller;

import com.Assignment.Task_Tracker.DTO.CreateTeamRequest;
import com.Assignment.Task_Tracker.DTO.TeamResponse;
import com.Assignment.Task_Tracker.Security.JwtUtil;
import com.Assignment.Task_Tracker.Service.TeamService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TeamController.class)
@WithMockUser(username = "user-1")
class TeamControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @MockitoBean private TeamService teamService;
    @MockitoBean private JwtUtil jwtUtil;

    @Test
    void createTeam_withValidBody_returnsCreated() throws Exception {
        TeamResponse response = TeamResponse.builder().id("team-1").name("Platform").build();
        when(teamService.createTeam(eq("user-1"), any(CreateTeamRequest.class))).thenReturn(response);

        CreateTeamRequest request = new CreateTeamRequest();
        request.setName("Platform");

        mockMvc.perform(post("/api/v1/teams").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Platform"));
    }

    @Test
    void createTeam_withoutName_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/teams").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getTeamTasks_returnsOk() throws Exception {
        when(teamService.getTeamTasks("team-1")).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/teams/team-1/tasks"))
                .andExpect(status().isOk());
    }

    @Test
    void addComment_withoutContent_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/teams/tasks/task-1/comments").with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}

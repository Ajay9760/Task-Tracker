package com.Assignment.Task_Tracker.Controller;

import com.Assignment.Task_Tracker.DTO.CreateTaskRequest;
import com.Assignment.Task_Tracker.DTO.MessageResponse;
import com.Assignment.Task_Tracker.DTO.PagedResponse;
import com.Assignment.Task_Tracker.DTO.TaskResponse;
import com.Assignment.Task_Tracker.DTO.UpdateTaskRequest;
import com.Assignment.Task_Tracker.Service.TaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/tasks")
@RequiredArgsConstructor
public class TaskController {

    private static final int MAX_PAGE_SIZE = 100;

    private final TaskService taskService;

    @PostMapping
    public ResponseEntity<TaskResponse> createTask(
            @Valid @RequestBody CreateTaskRequest request,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(taskService.createTask(authentication.getName(), request));
    }

    @GetMapping
    public ResponseEntity<PagedResponse<TaskResponse>> getAllTasks(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        PageRequest pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ResponseEntity.ok(taskService.getAllTasks(authentication.getName(), status, search, pageable));
    }

    @GetMapping("/{taskId}")
    public ResponseEntity<TaskResponse> getTask(
            @PathVariable String taskId,
            Authentication authentication) {
        return ResponseEntity.ok(taskService.getTaskById(taskId, authentication.getName()));
    }

    @PutMapping("/{taskId}")
    public ResponseEntity<TaskResponse> updateTask(
            @PathVariable String taskId,
            @Valid @RequestBody UpdateTaskRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(taskService.updateTask(taskId, authentication.getName(), request));
    }

    @PatchMapping("/{taskId}/assign")
    public ResponseEntity<TaskResponse> assignTask(
            @PathVariable String taskId,
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        return ResponseEntity.ok(taskService.assignTask(taskId, body.get("userId"), authentication.getName()));
    }

    @PatchMapping("/{taskId}/status")
    public ResponseEntity<TaskResponse> updateStatus(
            @PathVariable String taskId,
            @RequestBody Map<String, String> body,
            Authentication authentication) {
        return ResponseEntity.ok(taskService.updateTaskStatus(taskId, body.get("status"), authentication.getName()));
    }

    @DeleteMapping("/{taskId}")
    public ResponseEntity<MessageResponse> deleteTask(
            @PathVariable String taskId,
            Authentication authentication) {
        taskService.deleteTask(taskId, authentication.getName());
        return ResponseEntity.ok(new MessageResponse("Task deleted successfully"));
    }
}

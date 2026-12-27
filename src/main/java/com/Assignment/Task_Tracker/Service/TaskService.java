package com.Assignment.Task_Tracker.Service;

import com.Assignment.Task_Tracker.DTO.CreateTaskRequest;
import com.Assignment.Task_Tracker.DTO.PagedResponse;
import com.Assignment.Task_Tracker.DTO.TaskResponse;
import com.Assignment.Task_Tracker.DTO.UpdateTaskRequest;
import com.Assignment.Task_Tracker.Entity.Task;
import com.Assignment.Task_Tracker.Entity.Team;
import com.Assignment.Task_Tracker.Entity.User;
import com.Assignment.Task_Tracker.Exception.BadRequestException;
import com.Assignment.Task_Tracker.Exception.ResourceNotFoundException;
import com.Assignment.Task_Tracker.Repository.TaskRepository;
import com.Assignment.Task_Tracker.Repository.TeamRepository;
import com.Assignment.Task_Tracker.Repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskService {

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final TeamRepository teamRepository;

    @Transactional
    public TaskResponse createTask(String userId, CreateTaskRequest request) {
        log.info("Creating new task for user: {}", userId);
        
        // Validate input
        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("User ID cannot be null or empty");
        }
        
        // Find and validate user
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        // Find and validate team/project
        Team team = teamRepository.findById(request.getProjectId())
                .orElseThrow(() -> new ResourceNotFoundException("Team", "id", request.getProjectId()));

        // Check if the user is a member of the team
        if (!team.getMembers().contains(user)) {
            throw new SecurityException(String.format("User %s is not authorized to create tasks in team %s",
                user.getId(), team.getId()));
        }

        // Build task
        Task task = Task.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .dueDate(request.getDueDate())
                .priority(request.getPriority() != null ? 
                    Task.Priority.valueOf(request.getPriority().toUpperCase()) : 
                    Task.Priority.MEDIUM)
                .team(team)
                .createdBy(user)
                .status(Task.TaskStatus.OPEN)
                .createdAt(LocalDateTime.now())
                .build();

        // Handle task assignment if specified
        if (request.getAssignedToId() != null && !request.getAssignedToId().trim().isEmpty()) {
            User assignedTo = userRepository.findById(request.getAssignedToId())
                    .orElseThrow(() -> new ResourceNotFoundException("User", "id", request.getAssignedToId()));
            
            if (!team.getMembers().contains(assignedTo)) {
                throw new IllegalStateException(String.format(
                    "Cannot assign task to user %s as they are not a member of team %s", 
                    assignedTo.getId(), team.getId()));
            }
            
            task.setAssignedTo(assignedTo);
        }

        try {
            task = taskRepository.save(task);
            log.info("Successfully created task with id: {}", task.getId());
            return mapToTaskResponse(task);
        } catch (Exception e) {
            log.error("Error creating task: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to create task: " + e.getMessage(), e);
        }
    }

    @Transactional(readOnly = true)
    public PagedResponse<TaskResponse> getAllTasks(String userId, String status, String search, Pageable pageable) {
        log.debug("Fetching tasks for user {} with status: {}, search: {}", userId, status, search);

        boolean hasSearch = search != null && !search.isBlank();
        boolean hasStatus = status != null && !status.isBlank();
        Task.TaskStatus taskStatus = hasStatus ? parseStatus(status) : null;

        Page<Task> page;
        if (hasSearch && hasStatus) {
            page = taskRepository.searchVisibleByStatus(userId, search.trim(), taskStatus, pageable);
        } else if (hasSearch) {
            page = taskRepository.searchVisible(userId, search.trim(), pageable);
        } else if (hasStatus) {
            page = taskRepository.findVisibleByStatus(userId, taskStatus, pageable);
        } else {
            page = taskRepository.findVisible(userId, pageable);
        }
        return PagedResponse.from(page.map(this::mapToTaskResponse));
    }

    @Transactional(readOnly = true)
    public TaskResponse getTaskById(String taskId, String userId) {
        log.debug("Fetching task with id: {}", taskId);
        Task task = findTask(taskId);
        requireTeamMember(task, userId);
        return mapToTaskResponse(task);
    }

    @Transactional
    public TaskResponse updateTask(String taskId, String currentUserId, UpdateTaskRequest request) {
        log.info("Updating task with id: {}", taskId);
        Task task = findTask(taskId);
        User currentUser = findUser(currentUserId);
        boolean isAssignee = task.getAssignedTo() != null && task.getAssignedTo().equals(currentUser);
        if (!isAssignee && !isCreatorOrTeamOwner(task, currentUser)) {
            throw new SecurityException("You don't have permission to update this task");
        }

        if (request.getTitle() != null && !request.getTitle().trim().isEmpty()) {
            task.setTitle(request.getTitle().trim());
        }
        if (request.getDescription() != null) {
            task.setDescription(request.getDescription().trim());
        }
        if (request.getDueDate() != null) {
            task.setDueDate(request.getDueDate());
        }
        if (request.getStatus() != null && !request.getStatus().trim().isEmpty()) {
            task.setStatus(parseStatus(request.getStatus()));
        }

        task = taskRepository.save(task);
        log.info("Updated task with id: {}", taskId);
        return mapToTaskResponse(task);
    }

    @Transactional
    public TaskResponse assignTask(String taskId, String userId, String currentUserId) {
        log.info("Assigning task {} to user {}", taskId, userId);
        
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));

        // Verify current user has permission (e.g., is team admin or task creator)
        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));
        
        if (!task.getCreatedBy().equals(currentUser) && !task.getTeam().getCreatedBy().equals(currentUser)) {
            throw new SecurityException("You don't have permission to assign this task");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        // Verify user is a member of the team
        if (!task.getTeam().getMembers().contains(user)) {
            throw new IllegalStateException("User is not a member of the task's team");
        }

        task.setAssignedTo(user);
        task = taskRepository.save(task);
        log.info("Assigned task {} to user {}", taskId, userId);
        return mapToTaskResponse(task);
    }

    @Transactional
    public TaskResponse updateTaskStatus(String taskId, String status, String currentUserId) {
        log.info("Updating status of task {} to {}", taskId, status);
        
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));

        // Verify current user is either assigned to the task or is the creator/team admin
        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));
        
        boolean isAssignedUser = task.getAssignedTo() != null && task.getAssignedTo().equals(currentUser);
        boolean isCreatorOrAdmin = task.getCreatedBy().equals(currentUser) || 
                                 task.getTeam().getCreatedBy().equals(currentUser);
        
        if (!isAssignedUser && !isCreatorOrAdmin) {
            throw new SecurityException("You don't have permission to update this task's status");
        }

        Task.TaskStatus newStatus = parseStatus(status);
        task.setStatus(newStatus);
        task = taskRepository.save(task);
        log.info("Updated status of task {} to {}", taskId, newStatus);
        return mapToTaskResponse(task);
    }

    @Transactional
    public void deleteTask(String taskId, String currentUserId) {
        log.info("Deleting task with id: {}", taskId);
        
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
        
        // Only allow task creator or team admin to delete
        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Current user not found"));
        
        if (!task.getCreatedBy().equals(currentUser) && !task.getTeam().getCreatedBy().equals(currentUser)) {
            throw new SecurityException("You don't have permission to delete this task");
        }
        
        taskRepository.delete(task);
        log.info("Deleted task with id: {}", taskId);
    }

    private Task findTask(String taskId) {
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));
    }

    private User findUser(String userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));
    }

    private Task.TaskStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            throw new BadRequestException("Status is required");
        }
        try {
            return Task.TaskStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Invalid status value: " + status);
        }
    }

    private void requireTeamMember(Task task, String userId) {
        boolean member = task.getTeam().getMembers().stream().anyMatch(m -> m.getId().equals(userId));
        if (!member) {
            throw new SecurityException("You are not a member of this task's team");
        }
    }

    private boolean isCreatorOrTeamOwner(Task task, User user) {
        return task.getCreatedBy().equals(user) || task.getTeam().getCreatedBy().equals(user);
    }

    private TaskResponse mapToTaskResponse(Task task) {
        return TaskResponse.builder()
                .id(task.getId())
                .title(task.getTitle())
                .description(task.getDescription())
                .dueDate(task.getDueDate())
                .status(task.getStatus() != null ? task.getStatus().name() : null)
                .priority(task.getPriority() != null ? task.getPriority().name() : null)
                .teamId(task.getTeam() != null ? task.getTeam().getId() : null)
                .teamName(task.getTeam() != null ? task.getTeam().getName() : null)
                .assignedToId(task.getAssignedTo() != null ? task.getAssignedTo().getId() : null)
                .assignedToName(task.getAssignedTo() != null ? 
                        String.format("%s %s", 
                            task.getAssignedTo().getFirstName(), 
                            task.getAssignedTo().getLastName()).trim() : null)
                .createdById(task.getCreatedBy() != null ? task.getCreatedBy().getId() : null)
                .createdByName(task.getCreatedBy() != null ? 
                        String.format("%s %s", 
                            task.getCreatedBy().getFirstName(), 
                            task.getCreatedBy().getLastName()).trim() : null)
                .createdAt(task.getCreatedAt())
                .updatedAt(task.getUpdatedAt())
                .commentCount(task.getComments() != null ? task.getComments().size() : 0)
                .attachmentCount(task.getAttachments() != null ? task.getAttachments().size() : 0)
                .build();
    }
}

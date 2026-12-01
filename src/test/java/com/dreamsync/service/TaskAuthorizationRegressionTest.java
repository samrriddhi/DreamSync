package com.dreamsync.service;

import com.dreamsync.entity.*;
import com.dreamsync.repository.*;
import com.dreamsync.exception.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskAuthorizationRegressionTest {
    @Mock TaskRepository taskRepository;
    @Mock ProjectRepository projectRepository;
    @Mock ProjectMemberRepository projectMemberRepository;
    @Mock WebSocketNotificationService webSocketNotificationService;
    @Mock CurrentUserService currentUserService;
    @Mock UserRepository userRepository;
    @Mock CommentRepository commentRepository;
    @Mock TaskDependencyRepository taskDependencyRepository;
    @Mock AttachmentService attachmentService;
    @Mock ActivityLogService activityLogService;
    @Mock NotificationService notificationService;
    @InjectMocks TaskService service;

    @Test
    void createRejectsMissingProject() {
        assertThrows(IllegalArgumentException.class, () -> service.createTask(new Task()));
        verifyNoInteractions(taskRepository, projectRepository, notificationService);
    }

    @Test
    void createRejectsUnknownProject() {
        Task task = new Task();
        Project project = new Project();
        project.setId(42L);
        task.setProject(project);
        when(projectRepository.findById(42L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.createTask(task));
        verifyNoInteractions(taskRepository, notificationService);
    }

    @Test
    void createRejectsNonMember() {
        Task task = new Task();
        Project project = new Project();
        project.setId(42L);
        task.setProject(project);
        User user = new User();
        when(projectRepository.findById(42L)).thenReturn(Optional.of(project));
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(projectMemberRepository.existsByProjectAndUser(project, user)).thenReturn(false);
        assertThrows(AccessDeniedException.class, () -> service.createTask(task));
        verifyNoInteractions(taskRepository, activityLogService, notificationService);
    }

    @Test
    void updateRejectsUnknownTask() {
        when(taskRepository.findById(42L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.updateTask(42L, new Task()));
        verifyNoMoreInteractions(taskRepository);
        verifyNoInteractions(notificationService);
    }

    @Test
    void deleteRejectsNonMemberBeforeSideEffects() {
        Task task = new Task();
        Project project = new Project();
        task.setProject(project);
        User user = new User();
        when(taskRepository.findById(42L)).thenReturn(Optional.of(task));
        when(currentUserService.getCurrentUser()).thenReturn(user);
        when(projectMemberRepository.findByProjectAndUser(project, user)).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class, () -> service.deleteTask(42L));
        verifyNoMoreInteractions(taskRepository);
        verifyNoInteractions(attachmentService, commentRepository, taskDependencyRepository,
                activityLogService, notificationService, webSocketNotificationService);
    }
}

package com.dreamsync.service;

import com.dreamsync.entity.*;
import com.dreamsync.enums.ProjectRole;
import com.dreamsync.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RolePermissionRegressionTest {
    @Mock ProjectRepository projects;
    @Mock OrganizationRepository organizations;
    @Mock ProjectMemberRepository members;
    @Mock OrganizationMemberRepository organizationMembers;
    @Mock CurrentUserService currentUser;
    @Mock TaskRepository tasks;
    @Mock CommentRepository comments;
    @Mock TaskDependencyRepository dependencies;
    @Mock AttachmentService attachments;
    @Mock ChatMessageRepository chat;
    @Mock ActivityLogService activity;
    @InjectMocks ProjectService service;

    private Project projectWithRole(ProjectRole role) {
        Project project = new Project();
        User user = new User();
        ProjectMember membership = new ProjectMember();
        membership.setRole(role);
        when(projects.findById(1L)).thenReturn(Optional.of(project));
        when(currentUser.getCurrentUser()).thenReturn(user);
        when(members.findByProjectAndUser(project,user)).thenReturn(Optional.of(membership));
        return project;
    }

    @Test
    void developerCannotUpdateProject() {
        projectWithRole(ProjectRole.DEVELOPER);
        assertThrows(AccessDeniedException.class, () -> service.updateProject(1L,new Project()));
        verify(projects,never()).save(any());
        verifyNoInteractions(activity);
    }

    @Test
    void testerCannotDeleteProject() {
        projectWithRole(ProjectRole.TESTER);
        assertThrows(AccessDeniedException.class, () -> service.deleteProject(1L));
        verify(projects,never()).delete(any());
        verifyNoInteractions(tasks,attachments,comments,dependencies,chat,activity);
    }

    @Test
    void managerCanUpdateProject() {
        Project existing = projectWithRole(ProjectRole.PROJECT_MANAGER);
        Project update = new Project();
        update.setName("Updated");
        when(projects.save(existing)).thenReturn(existing);
        assertSame(existing,service.updateProject(1L,update));
        assertEquals("Updated",existing.getName());
        verify(activity).logActivity("PROJECT_UPDATED","Updated project: Updated");
    }
}

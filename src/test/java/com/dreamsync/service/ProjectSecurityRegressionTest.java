package com.dreamsync.service;

import com.dreamsync.entity.*;
import com.dreamsync.repository.*;
import com.dreamsync.exception.ResourceNotFoundException;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import java.util.Optional;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectSecurityRegressionTest {
    @Mock ProjectRepository projects;
    @Mock OrganizationRepository organizations;
    @Mock ProjectMemberRepository members;
    @Mock OrganizationMemberRepository organizationMembers;
    @Mock TaskRepository tasks;
    @Mock CommentRepository comments;
    @Mock TaskDependencyRepository dependencies;
    @Mock AttachmentService attachments;
    @Mock ChatMessageRepository chat;
    @Mock ActivityLogService activity;
    @Mock CurrentUserService currentUser;
    @Mock UserRepository users;
    @InjectMocks ProjectService service;

    @BeforeEach
    @AfterEach
    void clearContext() { SecurityContextHolder.clearContext(); }

    @Test
    void anonymousUserCannotResolveIdentity() {
        assertThrows(AccessDeniedException.class, () -> new CurrentUserService(users).getCurrentUser());
        verifyNoInteractions(users);
    }

    @Test
    void invalidPrincipalCannotResolveIdentity() {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("anonymous", null));
        assertThrows(AccessDeniedException.class, () -> new CurrentUserService(users).getCurrentUser());
        verifyNoInteractions(users);
    }

    @Test
    void authenticatedUserIsReloadedFromRepository() {
        User principal = new User();
        principal.setId(1L);
        User persisted = new User();
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(principal, null, List.of()));
        when(users.findById(1L)).thenReturn(Optional.of(persisted));
        assertSame(persisted, new CurrentUserService(users).getCurrentUser());
    }

    @Test
    void deletedUserCannotResolveIdentity() {
        User principal = new User();
        principal.setId(1L);
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(principal, null, List.of()));
        when(users.findById(1L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> new CurrentUserService(users).getCurrentUser());
    }

    @Test
    void nonMemberCannotReadProject() {
        Project project = new Project();
        User user = new User();
        when(projects.findById(1L)).thenReturn(Optional.of(project));
        when(currentUser.getCurrentUser()).thenReturn(user);
        when(members.existsByProjectAndUser(project,user)).thenReturn(false);
        assertThrows(AccessDeniedException.class, () -> service.getProjectById(1L));
    }

    @Test
    void nonMemberCannotDeleteProject() {
        Project project = new Project();
        User user = new User();
        when(projects.findById(1L)).thenReturn(Optional.of(project));
        when(currentUser.getCurrentUser()).thenReturn(user);
        when(members.findByProjectAndUser(project,user)).thenReturn(Optional.empty());
        assertThrows(AccessDeniedException.class, () -> service.deleteProject(1L));
        verifyNoInteractions(tasks, comments, dependencies, attachments, chat, activity);
        verify(projects, never()).delete(any());
    }

    @Test
    void missingOrganizationRejectedBeforeCreation() {
        assertThrows(IllegalArgumentException.class, () -> service.createProject(new Project()));
        verifyNoInteractions(projects, organizations, members, activity);
    }
}

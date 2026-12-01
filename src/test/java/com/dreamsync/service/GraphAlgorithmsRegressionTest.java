package com.dreamsync.service;

import com.dreamsync.entity.*;
import com.dreamsync.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GraphAlgorithmsRegressionTest {
    @Mock TaskDependencyRepository dependencies;
    @Mock TaskRepository tasks;
    @Mock ProjectRepository projects;
    @Mock ProjectMemberRepository members;
    @Mock CurrentUserService currentUser;

    private Task task(long id, String title, Integer hours) {
        Task task = new Task();
        task.setId(id);
        task.setTitle(title);
        task.setEstimatedHours(hours);
        return task;
    }

    private TaskDependency edge(Task task, Task prerequisite) {
        TaskDependency dependency = new TaskDependency();
        dependency.setTask(task);
        dependency.setDependsOnTask(prerequisite);
        return dependency;
    }

    @Test
    void rejectsSelfDependency() {
        assertTrue(new CycleDetectionService(dependencies).hasCycle(1L, 1L));
        verifyNoInteractions(dependencies);
    }

    @Test
    void detectsTransitiveCycle() {
        Task a = task(1, "A", 2), b = task(2, "B", 3), c = task(3, "C", 4);
        when(dependencies.findByTaskId(2L)).thenReturn(List.of(edge(b, c)));
        when(dependencies.findByTaskId(3L)).thenReturn(List.of(edge(c, a)));
        assertTrue(new CycleDetectionService(dependencies).hasCycle(1L, 2L));
    }

    @Test
    void allowsAcyclicDependency() {
        when(dependencies.findByTaskId(2L)).thenReturn(List.of());
        assertFalse(new CycleDetectionService(dependencies).hasCycle(1L, 2L));
    }

    private CriticalPathService criticalPath(List<Task> nodes, List<TaskDependency> edges) {
        Project project = new Project();
        project.setName("Test project");
        User user = new User();
        when(projects.findById(10L)).thenReturn(Optional.of(project));
        when(currentUser.getCurrentUser()).thenReturn(user);
        when(members.existsByProjectAndUser(project, user)).thenReturn(true);
        when(tasks.findByProjectId(10L)).thenReturn(nodes);
        when(dependencies.findByProjectId(10L)).thenReturn(edges);
        return new CriticalPathService(projects, tasks, dependencies, members, currentUser);
    }

    @Test
    void choosesLongestWeightedPath() {
        Task a = task(1, "A", 2), b = task(2, "B", 8),
             c = task(3, "C", 3), d = task(4, "D", 4);
        var result = criticalPath(List.of(a,b,c,d),
                List.of(edge(b,a), edge(c,a), edge(d,b), edge(d,c))).findCriticalPath(10L);
        assertEquals(List.of("A","B","D"), result.getCriticalPath());
        assertEquals(14, result.getTotalEstimatedHours());
    }

    @Test
    void emptyProjectHasZeroDuration() {
        var result = criticalPath(List.of(), List.of()).findCriticalPath(10L);
        assertTrue(result.getCriticalPath().isEmpty());
        assertEquals(0, result.getTotalEstimatedHours());
    }

    @Test
    void rejectsCyclicProjectGraph() {
        Task a = task(1, "A", 2), b = task(2, "B", 3);
        var service = criticalPath(List.of(a,b), List.of(edge(a,b),edge(b,a)));
        assertThrows(IllegalStateException.class, () -> service.findCriticalPath(10L));
    }

    @Test
    void ignoresDependenciesOutsideProject() {
        Task a = task(1, "A", 5), external = task(2, "External", 100);
        var result = criticalPath(List.of(a), List.of(edge(a,external))).findCriticalPath(10L);
        assertEquals(List.of("A"), result.getCriticalPath());
        assertEquals(5, result.getTotalEstimatedHours());
    }
}

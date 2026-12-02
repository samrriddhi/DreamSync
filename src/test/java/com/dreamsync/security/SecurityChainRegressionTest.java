package com.dreamsync.security;

import com.dreamsync.controller.TaskController;
import com.dreamsync.entity.User;
import com.dreamsync.enums.Role;
import com.dreamsync.repository.UserRepository;
import com.dreamsync.service.TaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import java.util.List;
import java.util.Optional;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = TaskController.class, properties = {
    "jwt.secret=test-only-signing-key-0123456789-abcdef",
    "jwt.expiration=60000",
    "app.cors.allowed-origins=http://localhost:5173"
})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class})
class SecurityChainRegressionTest {
    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @MockitoBean UserRepository users;
    @MockitoBean TaskService tasks;

    @Test
    void anonymousRequestRejected() throws Exception {
        mvc.perform(get("/tasks")).andExpect(status().isUnauthorized());
        verifyNoInteractions(tasks);
    }

    @Test
    void malformedBearerRejected() throws Exception {
        mvc.perform(get("/tasks").header("Authorization","Bearer invalid"))
            .andExpect(status().isUnauthorized());
        verifyNoInteractions(tasks);
    }

    @Test
    void validBearerAllowsProtectedEndpoint() throws Exception {
        User user = new User(1L,"Test User","test@example.com","unused",Role.DEVELOPER);
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        when(tasks.getAllTaskResponses()).thenReturn(List.of());
        mvc.perform(get("/tasks").header("Authorization","Bearer "+jwt.generateToken(user.getEmail())))
            .andExpect(status().isOk()).andExpect(content().json("[]"));
        verify(tasks).getAllTaskResponses();
    }

    @Test
    void validTokenForMissingUserRejected() throws Exception {
        when(users.findByEmail("missing@example.com")).thenReturn(Optional.empty());
        mvc.perform(get("/tasks").header("Authorization","Bearer "+jwt.generateToken("missing@example.com")))
            .andExpect(status().isUnauthorized());
        verifyNoInteractions(tasks);
    }
}

package com.dreamsync.controller;

import com.dreamsync.service.TaskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.MediaType;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TaskApiRegressionTest {
    private TaskService service;
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        service = mock(TaskService.class);
        mvc = MockMvcBuilders.standaloneSetup(new TaskController(service)).build();
    }

    @Test
    void listReturnsJsonArray() throws Exception {
        when(service.getAllTaskResponses()).thenReturn(List.of());
        mvc.perform(get("/tasks")).andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void blankTitleRejectedBeforeServiceCall() throws Exception {
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\"}"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void malformedJsonRejected() throws Exception {
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{"))
            .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void deleteDelegatesToService() throws Exception {
        mvc.perform(delete("/tasks/42")).andExpect(status().isOk())
            .andExpect(content().string("Task deleted successfully"));
        verify(service).deleteTask(42L);
    }
}

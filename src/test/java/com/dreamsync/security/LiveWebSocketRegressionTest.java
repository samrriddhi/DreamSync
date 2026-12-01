package com.dreamsync.security;

import com.dreamsync.config.WebSocketConfig;
import com.dreamsync.entity.User;
import com.dreamsync.enums.Role;
import com.dreamsync.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(classes = LiveWebSocketRegressionTest.TestApplication.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {"jwt.secret=test-only-signing-key-0123456789-abcdef", "jwt.expiration=60000"})
class LiveWebSocketRegressionTest {
    @TestConfiguration
    @EnableAutoConfiguration(exclude = {DataSourceAutoConfiguration.class, HibernateJpaAutoConfiguration.class})
    @Import({WebSocketConfig.class, WebSocketAuthenticationInterceptor.class,
        SecurityConfig.class, JwtAuthenticationFilter.class, JwtService.class})
    static class TestApplication {}

    @LocalServerPort int port;
    @Autowired JwtService jwt;
    @MockitoBean UserRepository users;
    @MockitoBean ProjectRepository projects;
    @MockitoBean ProjectMemberRepository members;

    @Test
    void validJwtEstablishesRealStompSession() throws Exception {
        User user = new User(1L,"Test","socket@example.com","unused",Role.DEVELOPER);
        when(users.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        StompHeaders headers = new StompHeaders();
        headers.add("Authorization", "Bearer " + jwt.generateToken(user.getEmail()));
        try {
            StompSession session = client.connectAsync("ws://localhost:" + port + "/ws-native",
                new WebSocketHttpHeaders(), headers, new StompSessionHandlerAdapter() {}).get(10, TimeUnit.SECONDS);
            try {
                assertTrue(session.isConnected());
                verify(users, atLeastOnce()).findByEmail(user.getEmail());
            } finally { session.disconnect(); }
        } finally { client.stop(); }
    }
}

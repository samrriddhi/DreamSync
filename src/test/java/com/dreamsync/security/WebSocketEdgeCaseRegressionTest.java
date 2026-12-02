package com.dreamsync.security;

import com.dreamsync.entity.User;
import com.dreamsync.repository.*;
import io.jsonwebtoken.MalformedJwtException;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.*;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WebSocketEdgeCaseRegressionTest {
    private final JwtService jwt = mock(JwtService.class);
    private final UserRepository users = mock(UserRepository.class);
    private final ProjectRepository projects = mock(ProjectRepository.class);
    private final ProjectMemberRepository members = mock(ProjectMemberRepository.class);
    private final MessageChannel channel = mock(MessageChannel.class);
    private final WebSocketAuthenticationInterceptor interceptor =
        new WebSocketAuthenticationInterceptor(jwt, users, projects, members);

    private Message<?> connect() {
        StompHeaderAccessor headers = StompHeaderAccessor.create(StompCommand.CONNECT);
        headers.setNativeHeader("Authorization", "Bearer token");
        return MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
    }

    private Message<?> subscribe(String destination, boolean authenticated) {
        StompHeaderAccessor headers = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        headers.setDestination(destination);
        if (authenticated) {
            headers.setUser(new UsernamePasswordAuthenticationToken("test@example.com", null, List.of()));
        }
        return MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
    }

    @Test
    void malformedJwtCannotConnect() {
        when(jwt.extractEmail("token")).thenThrow(new MalformedJwtException("invalid"));
        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(connect(), channel));
        verifyNoInteractions(users, projects, members);
    }

    @Test
    void deletedUserCannotConnect() {
        when(jwt.extractEmail("token")).thenReturn("test@example.com");
        when(users.findByEmail("test@example.com")).thenReturn(Optional.empty());
        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(connect(), channel));
    }

    @Test
    void anonymousPrivateSubscriptionRejected() {
        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(
            subscribe("/user/queue/notifications", false), channel));
        verifyNoInteractions(users, projects, members);
    }

    @Test
    void missingProjectSubscriptionRejected() {
        User user = new User();
        when(users.findByEmail("test@example.com")).thenReturn(Optional.of(user));
        when(projects.findById(42L)).thenReturn(Optional.empty());
        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(
            subscribe("/topic/projects/42/chat", true), channel));
        verifyNoInteractions(members);
    }

    @Test
    void overflowingProjectIdRejectedBeforeLookup() {
        assertThrows(MessageDeliveryException.class, () -> interceptor.preSend(
            subscribe("/topic/projects/999999999999999999999999/chat", true), channel));
        verifyNoInteractions(users, projects, members);
    }
}

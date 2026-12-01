package com.dreamsync.security;

import com.dreamsync.repository.UserRepository;
import io.jsonwebtoken.MalformedJwtException;
import org.junit.jupiter.api.*;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import jakarta.servlet.FilterChain;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class JwtFilterRegressionTest {
    private JwtService jwt;
    private UserRepository users;
    private JwtAuthenticationFilter filter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private FilterChain chain;

    @BeforeEach
    void setup() {
        SecurityContextHolder.clearContext();
        jwt = mock(JwtService.class);
        users = mock(UserRepository.class);
        filter = new JwtAuthenticationFilter(jwt, users);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
        chain = mock(FilterChain.class);
    }

    @AfterEach
    void cleanup() { SecurityContextHolder.clearContext(); }

    @Test
    void missingHeaderDelegatesToSecurityChain() throws Exception {
        filter.doFilter(request, response, chain);
        verify(chain).doFilter(request, response);
        verifyNoInteractions(jwt, users);
    }

    @Test
    void nonBearerHeaderDelegatesToSecurityChain() throws Exception {
        request.addHeader("Authorization", "Basic abc");
        filter.doFilter(request, response, chain);
        verify(chain).doFilter(request, response);
        verifyNoInteractions(jwt, users);
    }

    @Test
    void malformedBearerReturnsUnauthorized() throws Exception {
        request.addHeader("Authorization", "Bearer invalid");
        when(jwt.extractEmail("invalid")).thenThrow(new MalformedJwtException("invalid"));
        filter.doFilter(request, response, chain);
        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(chain, users);
    }

    @Test
    void unknownUserReturnsUnauthorized() throws Exception {
        request.addHeader("Authorization", "Bearer token");
        when(jwt.extractEmail("token")).thenReturn("missing@example.com");
        when(users.findByEmail("missing@example.com")).thenReturn(Optional.empty());
        filter.doFilter(request, response, chain);
        assertEquals(401, response.getStatus());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(chain);
    }
}

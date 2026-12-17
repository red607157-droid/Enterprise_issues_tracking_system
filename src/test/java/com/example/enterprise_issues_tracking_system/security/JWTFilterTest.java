package com.example.enterprise_issues_tracking_system.security;

import com.example.enterprise_issues_tracking_system.entity.User;
import com.example.enterprise_issues_tracking_system.entity.UserStatus;
import com.example.enterprise_issues_tracking_system.repository.UserRepository;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JWTFilterTest {

    @Mock private UserRepository userRepository;
    @Mock private JWTUtil jwtUtil;
    @Mock private CustomUserDetails customUserDetails;
    @Mock private FilterChain chain;

    @InjectMocks
    private JWTFilter jwtFilter;

    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @BeforeEach
    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private User userWithStatus(UserStatus status) {
        User user = new User();
        user.setId(1L);
        user.setEmail("a@x.com");
        user.setUserStatus(status);
        return user;
    }

    private void givenValidTokenFor(User user) {
        request.addHeader("Authorization", "Bearer tok");
        when(jwtUtil.isTokenValid("tok")).thenReturn(true);
        when(jwtUtil.extractUserId("tok")).thenReturn(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.ofNullable(user));
    }

    @Test
    void doFilter_whenNoAuthorizationHeader_shouldContinueWithoutAuthentication() throws Exception {
        jwtFilter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(jwtUtil, userRepository);
    }

    @Test
    void doFilter_whenHeaderIsNotBearer_shouldContinueWithoutAuthentication() throws Exception {
        request.addHeader("Authorization", "Basic abc123");

        jwtFilter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(jwtUtil, userRepository);
    }

    @Test
    void doFilter_whenTokenIsInvalid_shouldContinueWithoutAuthentication() throws Exception {
        request.addHeader("Authorization", "Bearer bad");
        when(jwtUtil.isTokenValid("bad")).thenReturn(false);

        jwtFilter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(userRepository);
    }

    @Test
    void doFilter_whenTokenIsValidAndUserActive_shouldAuthenticate() throws Exception {
        User user = userWithStatus(UserStatus.ACTIVE);
        givenValidTokenFor(user);

        jwtFilter.doFilter(request, response, chain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(authentication);
        assertSame(user, ((UserPrincipal) authentication.getPrincipal()).getUser());
        verify(chain).doFilter(request, response);
    }

    @Test
    void doFilter_whenUserIsSuspended_shouldNotAuthenticate() throws Exception {
        givenValidTokenFor(userWithStatus(UserStatus.SUSPENDED));

        jwtFilter.doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain).doFilter(request, response);
    }

    @Test
    void doFilter_whenUserIsPending_shouldNotAuthenticate() throws Exception {
        givenValidTokenFor(userWithStatus(UserStatus.PENDING));

        jwtFilter.doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain).doFilter(request, response);
    }

    @Test
    void doFilter_whenUserNoLongerExists_shouldContinueOnceWithoutAuthentication() throws Exception {
        givenValidTokenFor(null);

        jwtFilter.doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(chain, times(1)).doFilter(request, response);
    }

    @Test
    void doFilter_whenBearerTokenIsEmpty_shouldContinueWithoutAuthentication() throws Exception {
        request.addHeader("Authorization", "Bearer ");
        when(jwtUtil.isTokenValid("")).thenReturn(false);

        jwtFilter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verifyNoInteractions(userRepository);
    }
}
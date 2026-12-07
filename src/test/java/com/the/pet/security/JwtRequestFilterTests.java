package com.the.pet.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;

class JwtRequestFilterTests {
    private final JwtTokenProvider provider = new JwtTokenProvider();
    private final JwtRequestFilter filter = new JwtRequestFilter(provider);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void validTokenSetsLoginName() throws Exception {
        var request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + provider.generateToken("user2"));
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        assertEquals("user2", SecurityContextHolder.getContext().getAuthentication().getName());
    }

    @Test
    void invalidTokenDoesNotAuthenticate() throws Exception {
        var request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer invalid");
        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }
}

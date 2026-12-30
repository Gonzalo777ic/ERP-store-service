package com.valeerp.kernel.company;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.valeerp.kernel.access.AccessDirectory;
import com.valeerp.kernel.access.UserAccess;
import com.valeerp.kernel.error.ProblemWriter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActiveCompanyFilterTest {

    private ActiveCompanyFilter filter;

    @BeforeEach
    void setUp() {
        CompanyContext.configureDefault(1L);
        AccessDirectory directory = new AccessDirectory() {
            @Override
            public Set<String> permissionsOf(Authentication authentication) {
                return Set.of();
            }

            @Override
            public UserAccess companiesOf(Authentication authentication) {
                return new UserAccess(Set.of(), List.of(
                        new UserAccess.Membership(2L, "Dos", "MEMBER", false),
                        new UserAccess.Membership(3L, "Tres", "MEMBER", true)), 3L);
            }
        };
        filter = new ActiveCompanyFilter(directory, new ProblemWriter(new ObjectMapper()), List.of("ROLE_CLIENT"));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("ana", null,
                List.of(new SimpleGrantedAuthority("ROLE_VENDOR"))));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        CompanyContext.clear();
    }

    @Test
    void bindsAMembershipCompany() throws Exception {
        assertEquals(2L, run("2", new MockHttpServletResponse()));
        assertFalse(CompanyContext.isBound());
    }

    @Test
    void fallsBackToTheUsersDefaultCompany() throws Exception {
        assertEquals(3L, run(null, new MockHttpServletResponse()));
    }

    @Test
    void deniesACompanyOutsideTheMemberships() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        assertNull(run("9", response));
        assertEquals(403, response.getStatus());
        assertTrue(response.getContentAsString().contains("ACCESS_DENIED"));
    }

    private Long run(String header, MockHttpServletResponse response) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/partners");
        if (header != null) {
            request.addHeader(CompanyContext.HEADER, header);
        }
        AtomicReference<Long> seen = new AtomicReference<>();
        filter.doFilter(request, response, (req, res) -> seen.set(CompanyContext.current()));
        return seen.get();
    }
}

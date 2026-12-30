package com.valeerp.kernel.access;

import com.valeerp.kernel.error.ErrorCode;
import com.valeerp.kernel.error.ProblemWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

@Component
public class IntegrationAuthFilter extends OncePerRequestFilter {

    public static final String PATH_PREFIX = "/api/integration/";
    public static final String AUTHORITY = "ROLE_INTERNAL";
    private static final String HEADER = "X-ValeERP-Integration";

    private final byte[] expectedToken;
    private final ProblemWriter problems;

    public IntegrationAuthFilter(@Value("${valeerp.integration.token}") String expectedToken,
                                 ProblemWriter problems) {
        this.expectedToken = expectedToken.getBytes(StandardCharsets.UTF_8);
        this.problems = problems;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(PATH_PREFIX);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String presented = request.getHeader(HEADER);
        if (presented == null || !MessageDigest.isEqual(expectedToken, presented.getBytes(StandardCharsets.UTF_8))) {
            problems.write(request, response, ErrorCode.UNAUTHENTICATED, "Token de integración inválido.");
            return;
        }
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "integration", null, List.of(new SimpleGrantedAuthority(AUTHORITY))));
        filterChain.doFilter(request, response);
    }
}

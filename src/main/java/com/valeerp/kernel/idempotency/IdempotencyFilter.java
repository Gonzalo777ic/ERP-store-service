package com.valeerp.kernel.idempotency;

import com.valeerp.kernel.Actors;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.error.ApiProblemException;
import com.valeerp.kernel.error.ProblemWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** Aplica idempotencia a las operaciones que la admiten cuando llega la cabecera. */
@Component
public class IdempotencyFilter extends OncePerRequestFilter {

    private final IdempotencyService service;
    private final ProblemWriter problems;

    public IdempotencyFilter(IdempotencyService service, ProblemWriter problems) {
        this.service = service;
        this.problems = problems;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String key = request.getHeader(IdempotencyService.HEADER);
        return key == null || key.isBlank() || !HttpMethod.POST.matches(request.getMethod())
                || IdempotentOperation.of(request.getRequestURI()).isEmpty();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            chain.doFilter(request, response);
            return;
        }
        String path = request.getRequestURI();
        IdempotentOperation operation = IdempotentOperation.of(path).orElseThrow();
        IdempotencyService.Scope scope = new IdempotencyService.Scope(CompanyContext.current(), Actors.current(),
                operation.key(path), request.getHeader(IdempotencyService.HEADER).trim());
        CachedBodyRequest cached = new CachedBodyRequest(request);
        IdempotencyService.StoredResponse stored;
        try {
            stored = service.claim(scope, cached.body());
        } catch (ApiProblemException ex) {
            problems.write(request, response, ex);
            return;
        }
        if (stored != null) {
            replay(response, stored);
            return;
        }
        ContentCachingResponseWrapper wrapper = new ContentCachingResponseWrapper(response);
        boolean completed = false;
        try {
            chain.doFilter(cached, wrapper);
            HttpStatus status = HttpStatus.resolve(wrapper.getStatus());
            if (status != null && status.is2xxSuccessful()) {
                service.complete(scope, new IdempotencyService.StoredResponse(wrapper.getStatus(),
                        wrapper.getContentType(), new String(wrapper.getContentAsByteArray(), StandardCharsets.UTF_8)));
                completed = true;
            }
        } finally {
            if (!completed) {
                service.release(scope);
            }
            wrapper.copyBodyToResponse();
        }
    }

    private static void replay(HttpServletResponse response, IdempotencyService.StoredResponse stored)
            throws IOException {
        response.setStatus(stored.status());
        if (stored.contentType() != null) {
            response.setContentType(stored.contentType());
        }
        response.setHeader(IdempotencyService.REPLAYED_HEADER, Boolean.TRUE.toString());
        if (stored.body() != null) {
            response.getOutputStream().write(stored.body().getBytes(StandardCharsets.UTF_8));
        }
    }
}

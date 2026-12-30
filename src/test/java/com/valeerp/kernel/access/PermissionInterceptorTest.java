package com.valeerp.kernel.access;

import com.valeerp.accounting.JournalEntryController;
import com.valeerp.kernel.DomainExceptionHandler;
import com.valeerp.partner.PartnerController;
import com.valeerp.sales.SaleOrderController;
import com.valeerp.store.service.controller.SaleController;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.HandlerMethod;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PermissionInterceptorTest {

    private static final Set<RequestMethod> WRITES = Set.of(RequestMethod.POST, RequestMethod.PUT,
            RequestMethod.PATCH, RequestMethod.DELETE);

    private final Set<String> granted = new HashSet<>();
    private PermissionInterceptor interceptor;

    @BeforeEach
    void setUp() {
        interceptor = new PermissionInterceptor(new AccessDirectory() {
            @Override
            public Set<String> permissionsOf(Authentication authentication) {
                return granted;
            }

            @Override
            public UserAccess companiesOf(Authentication authentication) {
                return new UserAccess(granted, List.of(), null);
            }
        });
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("vendedor", null, List.of()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void deniesWriteWithoutTheRequiredPermission() {
        granted.add(WritePermission.SALES_CLIENT_WRITE.code());
        assertThrows(AccessDeniedException.class, () -> call(PartnerController.class, "create", "/api/partners"));
    }

    @Test
    void deniesSaleOrderSaleAndJournalEntryCreation() {
        assertThrows(AccessDeniedException.class, () -> call(SaleOrderController.class, "create", "/api/sales/orders"));
        assertThrows(AccessDeniedException.class, () -> call(SaleController.class, "createSale", "/api/store/sales"));
        Method entry = Arrays.stream(JournalEntryController.class.getDeclaredMethods())
                .filter(m -> m.isAnnotationPresent(RequiresPermission.class)
                        && m.getAnnotation(RequiresPermission.class).value() == WritePermission.ACCOUNTING_ENTRY_CREATE)
                .findFirst().orElseThrow();
        assertThrows(AccessDeniedException.class,
                () -> call(JournalEntryController.class, entry.getName(), "/api/accounting/journal-entries"));
    }

    @Test
    void allowsWriteWithTheRequiredPermission() throws Exception {
        granted.add(WritePermission.SALES_CLIENT_CREATE.code());
        assertTrue(call(PartnerController.class, "create", "/api/partners"));
    }

    @Test
    void rejectsUnauthenticatedWrites() {
        SecurityContextHolder.clearContext();
        assertThrows(AuthenticationCredentialsNotFoundException.class,
                () -> call(PartnerController.class, "create", "/api/partners"));
    }

    @Test
    void rejectsUndeclaredWrites() throws Exception {
        HandlerMethod handler = new HandlerMethod(new Undeclared(), Undeclared.class.getMethod("write"));
        assertThrows(AccessDeniedException.class, () -> interceptor.preHandle(
                new MockHttpServletRequest("POST", "/api/x"), new MockHttpServletResponse(), handler));
    }

    @Test
    void leavesIntegrationEndpointsToTheIntegrationToken() throws Exception {
        HandlerMethod handler = new HandlerMethod(new Undeclared(), Undeclared.class.getMethod("write"));
        assertTrue(interceptor.preHandle(new MockHttpServletRequest("POST", "/api/integration/events"),
                new MockHttpServletResponse(), handler));
    }

    @Test
    void rendersAccessDeniedAsProblemDetail() {
        ResponseEntity<Object> response = new DomainExceptionHandler().accessDenied(
                new AccessDeniedException("x"), new MockHttpServletRequest("POST", "/api/partners"));
        ProblemDetail problem = (ProblemDetail) response.getBody();
        assertEquals(403, response.getStatusCode().value());
        assertEquals("ACCESS_DENIED", problem.getProperties().get("code"));
        assertEquals(problem.getDetail(), problem.getProperties().get("message"));
        assertEquals(List.of(), problem.getProperties().get("errors"));
    }

    @Test
    void everyWriteEndpointDeclaresItsAccess() throws Exception {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<String> missing = new ArrayList<>();
        for (BeanDefinition definition : scanner.findCandidateComponents("com.valeerp")) {
            Class<?> type = Class.forName(definition.getBeanClassName());
            if (type.getSimpleName().equals("InboxController")) {
                continue;
            }
            for (Method method : type.getDeclaredMethods()) {
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (mapping == null || Arrays.stream(mapping.method()).noneMatch(WRITES::contains)) {
                    continue;
                }
                if (!method.isAnnotationPresent(RequiresPermission.class)
                        && !method.isAnnotationPresent(SelfServiceEndpoint.class)
                        && !method.isAnnotationPresent(PublicEndpoint.class)) {
                    missing.add(type.getSimpleName() + "." + method.getName());
                }
            }
        }
        assertEquals(List.of(), missing);
    }

    private boolean call(Class<?> controller, String name, String path) throws Exception {
        Method method = Arrays.stream(controller.getDeclaredMethods())
                .filter(m -> m.getName().equals(name)).findFirst().orElseThrow();
        Object bean = org.mockito.Mockito.mock(controller);
        return interceptor.preHandle(new MockHttpServletRequest("POST", path), new MockHttpServletResponse(),
                new HandlerMethod(bean, method));
    }

    static class Undeclared {
        public void write() {
        }
    }
}

package com.valeerp.kernel.company;

import com.valeerp.kernel.access.AccessDirectory;
import com.valeerp.kernel.access.UserAccess;
import com.valeerp.kernel.error.ApiProblemException;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.error.ErrorCode;
import com.valeerp.kernel.error.ProblemWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import com.valeerp.kernel.access.IntegrationAuthFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

import java.util.List;
import java.util.Set;

/** Fija la compañía activa de la petición tras validarla contra las pertenencias del usuario. */
@Component
public class ActiveCompanyFilter extends OncePerRequestFilter {

    static final String COMPANY_PARAM = "companyId";
    private static final String API_PREFIX = "/api/";

    private final AccessDirectory directory;
    private final Set<String> externalRoles;
    private final ProblemWriter problems;

    public ActiveCompanyFilter(AccessDirectory directory, ProblemWriter problems,
                                    @Value("${valeerp.company.external-roles}") List<String> externalRoles) {
        this.directory = directory;
        this.problems = problems;
        this.externalRoles = Set.copyOf(externalRoles);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(API_PREFIX);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        CompanyContext.clear();
        try {
            Long companyId = resolve(request, request.getHeader(CompanyContext.HEADER));
            String param = request.getParameter(COMPANY_PARAM);
            if (param != null && !param.isBlank() && !companyId.equals(parse(param))) {
                throw new ApiProblemException(ErrorCode.ACCESS_DENIED,
                        "La compañía indicada no coincide con la compañía activa");
            }
            CompanyContext.bind(companyId);
            response.setHeader(CompanyContext.HEADER, companyId.toString());
        } catch (ApiProblemException ex) {
            problems.write(request, response, ex);
            return;
        } catch (DomainException ex) {
            problems.write(request, response, ErrorCode.VALIDATION_ERROR, ex.getMessage());
            return;
        }
        try {
            chain.doFilter(request, response);
        } finally {
            CompanyContext.clear();
        }
    }

    private Long resolve(HttpServletRequest request, String requested) {
        boolean absent = requested == null || requested.isBlank();
        if (request.getRequestURI().startsWith(IntegrationAuthFilter.PATH_PREFIX)) {
            return absent ? CompanyContext.defaultCompany() : parse(requested);
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return CompanyContext.defaultCompany();
        }
        if (isExternal(authentication)) {
            Long fallback = CompanyContext.defaultCompany();
            if (!absent && !fallback.equals(parse(requested))) {
                throw denied();
            }
            return fallback;
        }
        UserAccess access = directory.companiesOf(authentication);
        if (absent) {
            if (access.defaultCompanyId() != null && access.belongsTo(access.defaultCompanyId())) {
                return access.defaultCompanyId();
            }
            if (access.companies().isEmpty()) {
                throw new ApiProblemException(ErrorCode.ACCESS_DENIED, "El usuario no pertenece a ninguna compañía");
            }
            return access.companies().get(0).companyId();
        }
        Long companyId = parse(requested);
        if (!access.belongsTo(companyId)) {
            throw denied();
        }
        return companyId;
    }

    private boolean isExternal(Authentication authentication) {
        return !authentication.getAuthorities().isEmpty() && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .allMatch(externalRoles::contains);
    }

    private static Long parse(String value) {
        try {
            return CompanyContext.require(Long.valueOf(value.trim()));
        } catch (NumberFormatException ex) {
            throw ApiProblemException.invalid("La compañía activa indicada no es válida");
        }
    }

    private static ApiProblemException denied() {
        return new ApiProblemException(ErrorCode.ACCESS_DENIED, "El usuario no pertenece a la compañía indicada");
    }
}

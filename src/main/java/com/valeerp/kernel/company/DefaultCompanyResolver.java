package com.valeerp.kernel.company;

import com.valeerp.kernel.access.IdentityAccessDirectory;
import com.valeerp.kernel.access.IdentityAccessDirectory.IdentityAccess;
import com.valeerp.kernel.access.UserAccess;
import com.valeerp.kernel.error.ApiProblemException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;

/** Obtiene de identidad la compañía por defecto y recuerda el último valor recibido. */
@Component
public class DefaultCompanyResolver {

    private static final Logger LOG = LoggerFactory.getLogger(DefaultCompanyResolver.class);
    private static final String MISSING_CODE = "DEFAULT_COMPANY_MISSING";

    private final IdentityAccessDirectory identity;
    private final JdbcTemplate jdbc;
    private final String referenceSubject;

    public DefaultCompanyResolver(IdentityAccessDirectory identity, JdbcTemplate jdbc,
                                  @Value("${valeerp.company.default-reference-subject}") String referenceSubject) {
        this.identity = identity;
        this.jdbc = jdbc;
        this.referenceSubject = referenceSubject;
        CompanyContext.useResolver(this::require);
    }

    public Long require() {
        if (CompanyContext.hasDefault()) {
            return CompanyContext.defaultCompany();
        }
        synchronized (this) {
            if (!CompanyContext.hasDefault()) {
                CompanyContext.configureDefault(resolve());
            }
            return CompanyContext.defaultCompany();
        }
    }

    /** Compañías conocidas del usuario de referencia; vacío si identidad no responde. */
    public List<UserAccess.Membership> knownCompanies() {
        try {
            return identity.accessOf(referenceSubject, List.of()).map(IdentityAccess::companies).orElse(List.of());
        } catch (ApiProblemException ex) {
            return List.of();
        }
    }

    private Long resolve() {
        try {
            Long companyId = fromIdentity();
            jdbc.update("INSERT INTO default_company_snapshot (id, company_id) VALUES (1, ?) "
                    + "ON CONFLICT (id) DO UPDATE SET company_id = EXCLUDED.company_id", companyId);
            return companyId;
        } catch (ApiProblemException ex) {
            List<Long> known = jdbc.queryForList("SELECT company_id FROM default_company_snapshot WHERE id = 1",
                    Long.class);
            if (known.isEmpty()) {
                throw ex;
            }
            LOG.warn("Identidad no disponible; se usa la última compañía por defecto conocida {}", known.get(0));
            return known.get(0);
        }
    }

    private Long fromIdentity() {
        IdentityAccess access = identity.accessOf(referenceSubject, List.of()).orElseThrow(this::missing);
        Long companyId = access.defaultCompanyId();
        if (companyId == null || companyId <= 0) {
            throw missing();
        }
        return companyId;
    }

    private ApiProblemException missing() {
        return new ApiProblemException(HttpStatus.SERVICE_UNAVAILABLE, MISSING_CODE,
                "Identidad no informó la compañía por defecto.");
    }
}

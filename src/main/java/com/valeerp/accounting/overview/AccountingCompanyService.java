package com.valeerp.accounting.overview;

import com.valeerp.accounting.overview.AccountingOverviewDtos.CompanyView;
import com.valeerp.kernel.access.AccessDirectory;
import com.valeerp.kernel.access.UserAccess;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.store.service.model.LegalEntity;
import com.valeerp.store.service.repository.LegalEntityRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/**
 * Compañías seleccionables en contabilidad: las pertenencias del usuario en identidad.
 * La compañía activa de la petición se marca como la predeterminada.
 */
@Service
@Transactional(readOnly = true)
public class AccountingCompanyService {

    private final LegalEntityRepository legalEntityRepository;
    private final AccessDirectory accessDirectory;

    public AccountingCompanyService(LegalEntityRepository legalEntityRepository, AccessDirectory accessDirectory) {
        this.legalEntityRepository = legalEntityRepository;
        this.accessDirectory = accessDirectory;
    }

    public Long resolve(Long companyId) {
        CompanyContext.ensureActive(companyId);
        return companyId == null ? CompanyContext.current() : companyId;
    }

    public List<CompanyView> companies() {
        Long active = CompanyContext.current();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        List<UserAccess.Membership> memberships = authentication == null
                ? List.of()
                : accessDirectory.companiesOf(authentication).companies();
        if (memberships.isEmpty()) {
            return List.of(toView(active, null, true));
        }
        return memberships.stream()
                .map(membership -> toView(membership.companyId(), membership.legalName(),
                        active.equals(membership.companyId())))
                .sorted(Comparator.comparing(CompanyView::defaultCompany).reversed()
                        .thenComparing(CompanyView::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private CompanyView toView(Long id, String legalName, boolean isDefault) {
        LegalEntity entity = legalEntityRepository.findPrincipalOf(id).orElse(null);
        String name = legalName != null ? legalName
                : entity != null ? entity.getLegalName()
                : AccountingOverviewPolicy.UNKNOWN_COMPANY_PREFIX + id;
        return new CompanyView(id, name, entity == null ? null : entity.getTaxId(), isDefault);
    }
}

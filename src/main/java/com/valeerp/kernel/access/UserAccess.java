package com.valeerp.kernel.access;

import java.util.List;
import java.util.Set;

/** Permisos y compañías vigentes del usuario autenticado. */
public record UserAccess(Set<String> permissions, List<Membership> companies, Long defaultCompanyId) {

    public record Membership(Long companyId, String legalName, String membershipRole, boolean defaultCompany) {
    }

    public boolean belongsTo(Long companyId) {
        return companies.stream().anyMatch(membership -> membership.companyId().equals(companyId));
    }
}

package com.valeerp.kernel.company;

import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

/** Impide escribir registros con compañía propia fuera de la compañía activa. */
public class CompanyGuard {

    @PrePersist
    @PreUpdate
    public void check(Object entity) {
        if (entity instanceof CompanyOwned owned) {
            CompanyContext.ensureActive(owned.getCompanyId());
        }
    }
}

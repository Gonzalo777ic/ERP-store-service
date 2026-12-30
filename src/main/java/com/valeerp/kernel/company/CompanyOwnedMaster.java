package com.valeerp.kernel.company;

import com.valeerp.kernel.SoftDeletable;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

/** Maestro que pertenece a la compañía activa. */
@MappedSuperclass
public abstract class CompanyOwnedMaster extends SoftDeletable implements CompanyOwned {

    @Column(name = CompanyContext.COLUMN, updatable = false)
    private Long companyId;

    @PrePersist
    @PreUpdate
    protected void assignCompany() {
        companyId = CompanyContext.stamp(companyId);
    }

    @Override
    public Long getCompanyId() {
        return companyId;
    }
}

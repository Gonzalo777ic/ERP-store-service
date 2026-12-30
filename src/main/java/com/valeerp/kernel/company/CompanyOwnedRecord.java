package com.valeerp.kernel.company;

import com.valeerp.kernel.DomainEntity;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;

/** Registro de libro que pertenece a la compañía activa. */
@MappedSuperclass
public abstract class CompanyOwnedRecord extends DomainEntity implements CompanyOwned {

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

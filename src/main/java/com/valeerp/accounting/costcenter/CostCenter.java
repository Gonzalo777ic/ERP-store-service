package com.valeerp.accounting.costcenter;

import jakarta.persistence.EntityListeners;
import com.valeerp.kernel.company.CompanyGuard;
import com.valeerp.kernel.company.CompanyOwned;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.kernel.SoftDeletable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

import java.util.Objects;

@Entity
@EntityListeners(CompanyGuard.class)
@Filter(name = CompanyContext.FILTER)
@Table(name = "accounting_cost_centers")
@SQLRestriction("deleted_at IS NULL")
public class CostCenter extends SoftDeletable implements CompanyOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(nullable = false, length = AccountingPolicy.CODE_MAX_LENGTH)
    private String code;

    @Column(nullable = false, length = AccountingPolicy.NAME_MAX_LENGTH)
    private String name;

    protected CostCenter() {
    }

    public static CostCenter open(Long companyId, String code, String name) {
        CostCenter center = new CostCenter();
        center.companyId = AccountingPolicy.requireCompany(companyId);
        center.rename(code, name);
        return center;
    }

    public void rename(String code, String name) {
        this.code = AccountingPolicy.requireCode(code, "El código del centro de costo");
        this.name = AccountingPolicy.requireText(name, AccountingPolicy.NAME_MAX_LENGTH, "El nombre del centro de costo");
    }

    public Long getId() {
        return id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof CostCenter center && id != null && id.equals(center.id));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}

package com.valeerp.accounting.posting;

import com.valeerp.kernel.DomainEntity;
import jakarta.persistence.EntityListeners;
import com.valeerp.kernel.company.CompanyGuard;
import com.valeerp.kernel.company.CompanyOwned;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.accounting.AccountingPolicy;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.Objects;

@Entity
@EntityListeners(CompanyGuard.class)
@Filter(name = CompanyContext.FILTER)
@Table(name = "accounting_posting_toggles",
        uniqueConstraints = @UniqueConstraint(columnNames = {"company_id", "kind"}))
public class PostingToggle extends DomainEntity implements CompanyOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private PostingKind kind;

    @Column(nullable = false)
    private boolean enabled;

    protected PostingToggle() {
    }

    public static PostingToggle of(Long companyId, PostingKind kind, boolean enabled) {
        PostingToggle toggle = new PostingToggle();
        toggle.companyId = AccountingPolicy.requireCompany(companyId);
        toggle.kind = kind;
        toggle.enabled = enabled;
        return toggle;
    }

    public void switchTo(boolean enabled) {
        this.enabled = enabled;
    }

    public PostingKind getKind() {
        return kind;
    }

    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof PostingToggle t && id != null && id.equals(t.id));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public Long getId() {
        return id;
    }

    @Override
    public Long getCompanyId() {
        return companyId;
    }
}

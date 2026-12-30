package com.valeerp.accounting.posting;

import com.valeerp.kernel.DomainEntity;
import jakarta.persistence.EntityListeners;
import com.valeerp.kernel.company.CompanyGuard;
import com.valeerp.kernel.company.CompanyOwned;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.LedgerAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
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
@Table(name = "accounting_posting_accounts",
        uniqueConstraints = @UniqueConstraint(columnNames = {"company_id", "posting_role"}))
public class PostingAccountSetting extends DomainEntity implements CompanyOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Enumerated(EnumType.STRING)
    @Column(name = "posting_role", nullable = false, length = 32)
    private PostingRole role;

    @Embedded
    private LedgerAccount account;

    protected PostingAccountSetting() {
    }

    public static PostingAccountSetting of(Long companyId, PostingRole role, LedgerAccount account) {
        PostingAccountSetting setting = new PostingAccountSetting();
        setting.companyId = AccountingPolicy.requireCompany(companyId);
        setting.role = role;
        setting.assign(account);
        return setting;
    }

    public void assign(LedgerAccount account) {
        this.account = account.requireClass(role.accountClass(), role.label());
    }

    public PostingRole getRole() {
        return role;
    }

    public LedgerAccount getAccount() {
        return account;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof PostingAccountSetting s && id != null && id.equals(s.id));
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

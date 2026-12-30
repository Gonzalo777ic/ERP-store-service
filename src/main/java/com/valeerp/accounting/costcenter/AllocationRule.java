package com.valeerp.accounting.costcenter;

import jakarta.persistence.EntityListeners;
import com.valeerp.kernel.company.CompanyGuard;
import com.valeerp.kernel.company.CompanyOwned;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.LedgerAccount;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.SoftDeletable;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Regla que reparte una cuenta de ingreso o gasto entre centros de costo. */
@Entity
@EntityListeners(CompanyGuard.class)
@Filter(name = CompanyContext.FILTER)
@Table(name = "accounting_allocation_rules")
@SQLRestriction("deleted_at IS NULL")
public class AllocationRule extends SoftDeletable implements CompanyOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Embedded
    private LedgerAccount account;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "accounting_allocation_shares", joinColumns = @JoinColumn(name = "rule_id"))
    private List<AllocationShare> shares = new ArrayList<>();

    protected AllocationRule() {
    }

    public static AllocationRule define(Long companyId, LedgerAccount account, List<AllocationShare> shares) {
        if (!AccountingPolicy.isResult(account.accountClass())) {
            throw new DomainException("Solo se distribuyen cuentas de ingreso o gasto");
        }
        AllocationRule rule = new AllocationRule();
        rule.companyId = AccountingPolicy.requireCompany(companyId);
        rule.account = account;
        rule.redistribute(shares);
        return rule;
    }

    public void redistribute(List<AllocationShare> next) {
        if (next == null || next.isEmpty()) {
            throw new DomainException("La distribución requiere al menos un centro de costo");
        }
        Set<Long> seen = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (AllocationShare share : next) {
            if (!seen.add(share.costCenterId())) {
                throw new DomainException("Un centro de costo está repetido en la distribución");
            }
            total = total.add(share.percent());
        }
        if (total.compareTo(AccountingPolicy.HUNDRED) != 0) {
            throw new DomainException("La distribución debe sumar 100% (actual " + total.toPlainString() + "%)");
        }
        shares.clear();
        shares.addAll(next);
    }

    /** Reparte el importe; el último centro absorbe el redondeo. */
    public List<Money> split(Money amount) {
        List<Money> parts = new ArrayList<>();
        Money allocated = Money.zero(amount.currency());
        for (int i = 0; i < shares.size(); i++) {
            Money part;
            if (i == shares.size() - 1) {
                part = amount.minus(allocated);
            } else {
                BigDecimal raw = amount.amount().multiply(shares.get(i).percent())
                        .divide(AccountingPolicy.HUNDRED, Money.SCALE, Money.ROUNDING);
                part = Money.of(raw, amount.currency()).cappedAt(amount.minus(allocated));
            }
            parts.add(part);
            allocated = allocated.plus(part);
        }
        return parts;
    }

    public boolean uses(Long costCenterId) {
        return shares.stream().anyMatch(share -> share.costCenterId().equals(costCenterId));
    }

    public Long getId() {
        return id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public LedgerAccount getAccount() {
        return account;
    }

    public List<AllocationShare> getShares() {
        return List.copyOf(shares);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof AllocationRule rule && id != null && id.equals(rule.id));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}

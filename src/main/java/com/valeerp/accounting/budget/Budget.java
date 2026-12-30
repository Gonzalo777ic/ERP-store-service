package com.valeerp.accounting.budget;

import jakarta.persistence.EntityListeners;
import com.valeerp.kernel.company.CompanyGuard;
import com.valeerp.kernel.company.CompanyOwned;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.SoftDeletable;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.SQLRestriction;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Presupuesto de un periodo por cuenta y centro de costo. */
@Entity
@EntityListeners(CompanyGuard.class)
@Filter(name = CompanyContext.FILTER)
@Table(name = "accounting_budgets")
@SQLRestriction("deleted_at IS NULL")
public class Budget extends SoftDeletable implements CompanyOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "period_id", nullable = false)
    private Long periodId;

    @Column(nullable = false, length = AccountingPolicy.NAME_MAX_LENGTH)
    private String name;

    @ElementCollection
    @CollectionTable(name = "accounting_budget_lines", joinColumns = @JoinColumn(name = "budget_id"))
    private List<BudgetLine> lines = new ArrayList<>();

    protected Budget() {
    }

    public static Budget plan(Long companyId, Long periodId, String name, List<BudgetLine> lines) {
        if (periodId == null) {
            throw new DomainException("El presupuesto exige un periodo");
        }
        Budget budget = new Budget();
        budget.companyId = AccountingPolicy.requireCompany(companyId);
        budget.periodId = periodId;
        budget.revise(name, lines);
        return budget;
    }

    public void revise(String name, List<BudgetLine> next) {
        if (next == null || next.isEmpty()) {
            throw new DomainException("El presupuesto requiere al menos una línea");
        }
        Set<String> seen = new HashSet<>();
        Set<String> global = new HashSet<>();
        Set<String> scoped = new HashSet<>();
        for (BudgetLine line : next) {
            String code = line.account().code();
            if (!seen.add(line.key())) {
                throw new DomainException("La cuenta " + code + " está repetida para el mismo centro de costo");
            }
            (line.costCenterId() == null ? global : scoped).add(code);
            if (global.contains(code) && scoped.contains(code)) {
                throw new DomainException("La cuenta " + code
                        + " se presupuesta en total o por centro de costo, no de ambas formas");
            }
        }
        this.name = AccountingPolicy.requireText(name, AccountingPolicy.NAME_MAX_LENGTH, "El nombre del presupuesto");
        lines.clear();
        lines.addAll(next);
    }

    public Long getId() {
        return id;
    }

    public Long getCompanyId() {
        return companyId;
    }

    public Long getPeriodId() {
        return periodId;
    }

    public String getName() {
        return name;
    }

    public List<BudgetLine> getLines() {
        return List.copyOf(lines);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Budget budget && id != null && id.equals(budget.id));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}

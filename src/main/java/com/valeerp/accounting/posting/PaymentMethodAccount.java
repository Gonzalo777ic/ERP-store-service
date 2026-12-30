package com.valeerp.accounting.posting;

import com.valeerp.kernel.DomainEntity;
import jakarta.persistence.EntityListeners;
import com.valeerp.kernel.company.CompanyGuard;
import com.valeerp.kernel.company.CompanyOwned;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.accounting.AccountClass;
import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.LedgerAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.Objects;

/** Cuenta contable asignada a un método de pago en una compañía. */
@Entity
@EntityListeners(CompanyGuard.class)
@Filter(name = CompanyContext.FILTER)
@Table(name = "accounting_payment_method_accounts",
        uniqueConstraints = @UniqueConstraint(columnNames = {"company_id", "payment_method_id"}))
public class PaymentMethodAccount extends DomainEntity implements CompanyOwned {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "payment_method_id", nullable = false)
    private Long paymentMethodId;

    @Embedded
    private LedgerAccount account;

    protected PaymentMethodAccount() {
    }

    public static PaymentMethodAccount of(Long companyId, Long paymentMethodId, LedgerAccount account) {
        PaymentMethodAccount mapping = new PaymentMethodAccount();
        mapping.companyId = AccountingPolicy.requireCompany(companyId);
        mapping.paymentMethodId = paymentMethodId;
        mapping.assign(account);
        return mapping;
    }

    public void assign(LedgerAccount account) {
        this.account = account.requireClass(AccountClass.ASSET, "El método de pago");
    }

    public Long getPaymentMethodId() {
        return paymentMethodId;
    }

    public LedgerAccount getAccount() {
        return account;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof PaymentMethodAccount m && id != null && id.equals(m.id));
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

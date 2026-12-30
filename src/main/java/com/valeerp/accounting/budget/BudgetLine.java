package com.valeerp.accounting.budget;

import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.LedgerAccount;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;

import java.math.BigDecimal;

@Embeddable
public class BudgetLine {

    @Embedded
    private LedgerAccount account;

    @Column(name = "cost_center_id")
    private Long costCenterId;

    @Column(nullable = false, precision = 19, scale = Money.SCALE)
    private BigDecimal amount;

    protected BudgetLine() {
    }

    public static BudgetLine of(LedgerAccount account, Long costCenterId, Money amount) {
        if (!AccountingPolicy.isResult(account.accountClass())) {
            throw new DomainException("Solo se presupuestan cuentas de ingreso o gasto");
        }
        if (amount == null || !amount.isPositive()) {
            throw new DomainException("El importe presupuestado debe ser mayor que cero");
        }
        BudgetLine line = new BudgetLine();
        line.account = account;
        line.costCenterId = costCenterId;
        line.amount = amount.amount();
        return line;
    }

    public LedgerAccount account() {
        return account;
    }

    public Long costCenterId() {
        return costCenterId;
    }

    public Money amount() {
        return AccountingPolicy.money(amount);
    }

    String key() {
        return account.code() + "|" + costCenterId;
    }
}

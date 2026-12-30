package com.valeerp.accounting.recurring;

import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.accounting.JournalEntryLineDraft;
import com.valeerp.accounting.LedgerAccount;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;

import java.math.BigDecimal;

@Embeddable
public class RecurringLine {

    @Embedded
    private LedgerAccount account;

    @Column(nullable = false, precision = 19, scale = Money.SCALE)
    private BigDecimal debit;

    @Column(nullable = false, precision = 19, scale = Money.SCALE)
    private BigDecimal credit;

    @Column(name = "cost_center_id")
    private Long costCenterId;

    protected RecurringLine() {
    }

    public static RecurringLine of(LedgerAccount account, Money debit, Money credit, Long costCenterId) {
        if (debit.isNegative() || credit.isNegative() || debit.isZero() == credit.isZero()) {
            throw new DomainException("Cada línea debe tener debe o haber, no ambos ni ninguno");
        }
        RecurringLine line = new RecurringLine();
        line.account = account;
        line.debit = debit.amount();
        line.credit = credit.amount();
        line.costCenterId = costCenterId;
        return line;
    }

    public LedgerAccount account() {
        return account;
    }

    public Money debit() {
        return AccountingPolicy.money(debit);
    }

    public Money credit() {
        return AccountingPolicy.money(credit);
    }

    public Long costCenterId() {
        return costCenterId;
    }

    JournalEntryLineDraft toDraft() {
        return new JournalEntryLineDraft(account.code(), account.name(), account.accountClass().name(),
                debit, credit, null, costCenterId);
    }
}

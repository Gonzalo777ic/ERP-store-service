package com.valeerp.accounting.asset;

import com.valeerp.kernel.company.CompanyOwnedRecord;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.accounting.AccountingPolicy;
import com.valeerp.kernel.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/** Cargo mensual de depreciación vinculado a su asiento. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "accounting_depreciation_charges",
        uniqueConstraints = @UniqueConstraint(columnNames = {"asset_id", "charge_date"}))
public class DepreciationCharge extends CompanyOwnedRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asset_id", nullable = false)
    private FixedAsset asset;

    @Column(name = "charge_date", nullable = false)
    private LocalDate chargeDate;

    @Column(nullable = false, precision = 19, scale = Money.SCALE)
    private BigDecimal amount;

    @Column(name = "journal_entry_id", nullable = false)
    private Long journalEntryId;

    protected DepreciationCharge() {
    }

    static DepreciationCharge of(FixedAsset asset, LocalDate date, Money amount, Long journalEntryId) {
        DepreciationCharge charge = new DepreciationCharge();
        charge.asset = asset;
        charge.chargeDate = date;
        charge.amount = amount.amount();
        charge.journalEntryId = journalEntryId;
        return charge;
    }

    public Long getId() {
        return id;
    }

    public LocalDate getChargeDate() {
        return chargeDate;
    }

    public Money amount() {
        return AccountingPolicy.money(amount);
    }

    public Long getJournalEntryId() {
        return journalEntryId;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof DepreciationCharge charge && id != null && id.equals(charge.id));
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}

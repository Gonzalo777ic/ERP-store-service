package com.valeerp.treasury;

import com.valeerp.kernel.company.CompanyOwnedRecord;
import org.hibernate.annotations.Filter;
import com.valeerp.kernel.company.CompanyContext;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.store.service.model.CashMovement;
import com.valeerp.store.service.model.CashMovementStatus;
import com.valeerp.store.service.model.CashMovementType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Línea de extracto bancario. El importe es con signo: abono positivo, cargo negativo. */
@Entity
@Filter(name = CompanyContext.FILTER)
@Table(name = "bank_statement_lines", indexes = {
        @Index(name = "bank_statement_lines_statement_idx", columnList = "statement_id")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BankStatementLine extends CompanyOwnedRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Getter(AccessLevel.NONE)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "statement_id", nullable = false)
    private BankStatement statement;

    @Column(name = "line_number", nullable = false)
    private int lineNumber;

    @Column(name = "operation_date", nullable = false)
    private LocalDate operationDate;

    @Column(nullable = false, length = TreasuryPolicy.CONCEPT_MAX_LENGTH)
    private String description;

    @Column(length = TreasuryPolicy.REFERENCE_MAX_LENGTH)
    private String reference;

    @Column(nullable = false, precision = 19, scale = Money.SCALE)
    private BigDecimal amount;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "matched_movement_id")
    private Long matchedMovementId;

    @Column(name = "matched_at")
    private Instant matchedAt;

    @Column(name = "matched_by", length = 120)
    private String matchedBy;

    static BankStatementLine create(BankStatement statement, int number, BankStatementCsvParser.Row row, String currency) {
        Money money = Money.of(row.amount(), currency);
        if (money.isZero()) {
            throw new DomainException("La línea " + number + " tiene importe cero");
        }
        BankStatementLine line = new BankStatementLine();
        line.statement = statement;
        line.lineNumber = number;
        line.operationDate = row.date();
        line.description = row.description();
        line.reference = row.reference();
        line.amount = money.amount();
        line.currencyCode = money.currency();
        return line;
    }

    public Money money() {
        return Money.of(amount, currencyCode);
    }

    public boolean isMatched() {
        return matchedMovementId != null;
    }

    public boolean accepts(CashMovement movement, Long bankAccountId) {
        return movement.getChannel() == CashChannel.BANK
                && bankAccountId.equals(movement.getBankAccountId())
                && movement.getStatus() == CashMovementStatus.PROCESSED
                && movement.getType() != CashMovementType.COMPENSATION
                && currencyCode.equals(movement.getCurrencyCode())
                && money().equals(movement.signedEffectOnCash());
    }

    void match(CashMovement movement, Long bankAccountId, String actor, Instant when) {
        if (isMatched()) {
            throw new DomainException("La línea ya está conciliada");
        }
        if (!accepts(movement, bankAccountId)) {
            throw new DomainException("El movimiento debe ser bancario, de la misma cuenta, moneda e importe");
        }
        this.matchedMovementId = movement.getId();
        this.matchedAt = when;
        this.matchedBy = actor;
    }

    void unmatch() {
        if (!isMatched()) {
            throw new DomainException("La línea no está conciliada");
        }
        release();
    }

    void release() {
        this.matchedMovementId = null;
        this.matchedAt = null;
        this.matchedBy = null;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof BankStatementLine line && id != null && id.equals(line.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
